package org.example.project.ui.projects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import org.example.project.ui.theme.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import org.example.project.ui.theme.ErpFilterChip as FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import org.example.project.ui.theme.OutlinedButton
import org.example.project.ui.theme.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import org.example.project.ui.theme.Tab
import org.example.project.ui.theme.SelectableText as Text
import org.example.project.ui.theme.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.example.project.dto.AttachmentEntityType
import org.example.project.dto.ProjectDto
import org.example.project.dto.ProjectStatus
import org.example.project.dto.TaskDto
import org.example.project.dto.UserDto
import org.example.project.dto.hasPermission
import org.example.project.ui.attachments.AttachmentsSection
import org.example.project.ui.conversations.ConversationPanel
import org.example.project.ui.conversations.ConversationViewModel
import org.example.project.ui.tasks.TaskCard
import org.example.project.ui.tasks.filterMine
import org.example.project.ui.theme.Brand
import org.example.project.ui.theme.EmptyState
import org.example.project.ui.theme.ErpIconGlyph
import org.example.project.ui.theme.GlassCard
import org.example.project.ui.theme.PillBadge
import org.example.project.ui.theme.SkeletonLine

@Composable
fun ProjectDetailScreen(
    project: ProjectDto,
    currentUser: org.example.project.dto.UserDto,
    users: List<UserDto>,
    detailLoading: Boolean,
    openError: org.example.project.dto.ApiError?,
    closeError: org.example.project.dto.ApiError?,
    isClosing: Boolean,
    memberError: org.example.project.dto.ApiError?,
    openForm: OpenProjectForm,
    // Единый enum вкладок: вкладки плана из master и обсуждение из feature.
    activeTab: ProjectTab,
    projectTasks: List<TaskDto>,
    projectTasksLoading: Boolean,
    projectTasksError: org.example.project.dto.ApiError?,
    onTabChange: (ProjectTab) -> Unit,
    onRefreshTasks: () -> Unit,
    // Единый колбэк открытия задачи: из всех вкладок карточки и чата.
    onOpenTask: (Long) -> Unit,
    conversationViewModel: ConversationViewModel,
    onOpenFormChange: (OpenProjectForm) -> Unit,
    onOpenProject: () -> Unit,
    onCloseProject: (String) -> Unit,
    onAddMember: (Long) -> Unit,
    onRemoveMember: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    // Вкладки карточки (PRJ-13/PRJ-14). Передаётся весь снимок состояния,
    // чтобы сигнатура не разрасталась на десять отдельных параметров.
    tabsState: ProjectsUiState? = null,
    onRefreshSupply: () -> Unit = {},
    onCreateSpecification: () -> Unit = {},
    onTabSelected: (ProjectTab) -> Unit = {},
    onTabRefresh: () -> Unit = {},
    onTaskStatusFilter: (org.example.project.dto.TaskStatus?) -> Unit = {},
    // План проекта (PRJ-08/09/10): этапы и риски.
    canManagePlan: Boolean = false,
    onRiskFilter: (org.example.project.dto.ProjectRiskStatus?) -> Unit = {},
    planActions: ProjectPlanActions = ProjectPlanActions()
) {
    val isOwner = project.ownerId == currentUser.id
    val canManageMembers = isOwner || currentUser.hasPermission("projects", "manage_members")
    val canClose = project.status in setOf(
        ProjectStatus.PLANNED,
        ProjectStatus.IN_PROGRESS,
        ProjectStatus.ON_HOLD,
        ProjectStatus.COMPLETED
    ) && (isOwner || currentUser.hasPermission("projects", "close_any")) &&
        currentUser.hasPermission("projects", "close")

    var closeRequested by remember(project.id) { mutableStateOf(false) }
    var closeReason by remember(project.id) { mutableStateOf("") }

    LaunchedEffect(project.status, project.version) {
        if (project.status == ProjectStatus.CLOSED) closeRequested = false
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            onClick = onBack,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("← К проектам")
                        }
                        PillBadge(
                            text = project.number,
                            accent = Brand.Indigo,
                            filled = true
                        )
                        StatusChip(status = project.status)
                    }
                    if (canClose) {
                        OutlinedButton(
                            onClick = { closeRequested = true },
                            enabled = !isClosing
                        ) {
                            Text(if (isClosing) "Завершение…" else "Завершить проект")
                        }
                    }
                }
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                project.fullName?.takeIf { it.isNotBlank() && it != project.name }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        ProjectNextActionBanner(
            project = project,
            tasks = projectTasks,
            tabsState = tabsState,
            onOpenTab = onTabChange
        )

        if (detailLoading) {
            Box(
                modifier = Modifier.fillMaxWidth().height(96.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        androidx.compose.material3.PrimaryScrollableTabRow(
            selectedTabIndex = activeTab.ordinal,
            edgePadding = 0.dp,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            ProjectTab.entries.forEach { tab ->
                val badgeCount = when (tab) {
                    ProjectTab.STAGES -> tabsState?.stages?.size?.takeIf { it > 0 } ?: tabsState?.planSummary?.stageCount
                    ProjectTab.TASKS -> projectTasks.size
                    ProjectTab.RISKS -> tabsState?.risks?.size?.takeIf { it > 0 } ?: tabsState?.planSummary?.openRiskCount
                    ProjectTab.DEMANDS -> tabsState?.demands?.size?.takeIf { it > 0 } ?: tabsState?.summary?.demandCount
                    ProjectTab.DOCUMENTS -> tabsState?.documents?.size?.takeIf { it > 0 } ?: tabsState?.summary?.documentCount
                    else -> null
                }
                val tabLabel = if (badgeCount != null && badgeCount > 0) "${tab.title} ($badgeCount)" else tab.title
                Tab(
                    selected = activeTab == tab,
                    onClick = { onTabChange(tab) },
                    text = {
                        Text(
                            text = tabLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (activeTab == tab) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                )
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
                ProjectTab.OVERVIEW -> ProjectOverviewTab(
                    project = project,
                    canClose = canClose,
                    isOwner = isOwner,
                    isClosing = isClosing,
                    openError = openError,
                    openForm = openForm,
                    onCloseRequest = { closeRequested = true },
                    onOpenFormChange = onOpenFormChange,
                    onOpenProject = onOpenProject,
                    summary = tabsState?.summary,
                    planSummary = tabsState?.planSummary,
                    supplyState = tabsState,
                    onRefreshSupply = onRefreshSupply,
                    onCreateSpecification = onCreateSpecification,
                    canCreateSpecification = currentUser.hasPermission("demands", "create") || currentUser.hasPermission("bom", "create"),
                    users = users,
                    canManageMembers = canManageMembers,
                    memberError = memberError,
                    onAddMember = onAddMember,
                    onRemoveMember = onRemoveMember,
                    canWriteAttachments = isOwner || currentUser.hasPermission("projects", "manage_members")
                )
                ProjectTab.TASKS -> ProjectTasksTab(
                    tasks = projectTasks,
                    users = users,
                    currentUserId = currentUser.id,
                    isLoading = projectTasksLoading,
                    error = projectTasksError,
                    onRefresh = onRefreshTasks,
                    onTaskClick = { onOpenTask(it.id) }
                )
                ProjectTab.DISCUSSION -> {
                    val conversationState by conversationViewModel.uiState.collectAsState()
                    val chat = conversationState.selectedConversation
                    Column(modifier = Modifier.fillMaxSize()) {
                        conversationState.error?.let {
                            ErrorMessageCard(
                                error = it,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        ConversationPanel(
                            messages = conversationState.messages,
                            canWrite = chat?.canWrite ?: false,
                            currentUserId = currentUser.id,
                            readOnlyHint = "Обсуждение доступно только для чтения.",
                            onDraftChange = conversationViewModel::updateDraft,
                            onSend = conversationViewModel::sendMessage,
                            onRefresh = { conversationViewModel.refreshMessages() },
                            onLoadMore = conversationViewModel::loadMoreNewer,
                            onPickFile = conversationViewModel::pickFile,
                            onClearFile = conversationViewModel::clearPendingFile,
                            onDownloadAttachment = conversationViewModel::downloadAttachment,
                            onOpenTask = onOpenTask,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            conversationKey = "PROJECT:${project.id}",
                            participants = chat?.members.orEmpty(),
                            forwardTargets = conversationState.items,
                            pinnedMessages = chat?.pinnedMessages.orEmpty(),
                            viewModel = conversationViewModel
                        )
                    }
                }
                ProjectTab.STAGES,
                ProjectTab.RISKS,
                ProjectTab.DEMANDS,
                ProjectTab.DOCUMENTS,
                ProjectTab.HISTORY -> {
                    if (tabsState != null) {
                        ProjectTabsSection(
                            state = tabsState,
                            currentUser = currentUser,
                            onTabSelected = onTabSelected,
                            onRefresh = onTabRefresh,
                            onTaskStatusFilter = onTaskStatusFilter,
                            onTaskClick = onOpenTask,
                            canManagePlan = canManagePlan,
                            onRiskFilter = onRiskFilter,
                            planActions = planActions,
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        )
                    }
                }
            }
        }
    }

    if (closeRequested) {
        org.example.project.ui.theme.ErpDialog(
            title = "Завершение проекта",
            glyph = ErpIconGlyph.Projects,
            gradient = org.example.project.ui.theme.Gradients.Sunset,
            width = 520.dp,
            confirmText = if (isClosing) "Завершение…" else "Подтвердить",
            onConfirm = { onCloseProject(closeReason) },
            confirmEnabled = !isClosing,
            onDismiss = { if (!isClosing) closeRequested = false }
        ) {
            Text("Связанные незавершённые процессы будут проверены сервером.")
            OutlinedTextField(
                value = closeReason,
                onValueChange = { closeReason = it },
                label = { Text("Комментарий") },
                enabled = !isClosing,
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            closeError?.let {
                Text(it.message, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun ProjectOverviewTab(
    project: ProjectDto,
    canClose: Boolean,
    isOwner: Boolean,
    isClosing: Boolean,
    openError: org.example.project.dto.ApiError?,
    openForm: OpenProjectForm,
    onCloseRequest: () -> Unit,
    onOpenFormChange: (OpenProjectForm) -> Unit,
    onOpenProject: () -> Unit,
    summary: org.example.project.dto.ProjectSummaryDto? = null,
    planSummary: org.example.project.dto.ProjectPlanSummaryDto? = null,
    supplyState: ProjectsUiState? = null,
    onRefreshSupply: () -> Unit = {},
    onCreateSpecification: () -> Unit = {},
    canCreateSpecification: Boolean = false,
    users: List<UserDto> = emptyList(),
    canManageMembers: Boolean = false,
    memberError: org.example.project.dto.ApiError? = null,
    onAddMember: (Long) -> Unit = {},
    onRemoveMember: (Long) -> Unit = {},
    canWriteAttachments: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ProjectPassportStrip(
            project = project,
            users = users,
            summary = summary,
            planSummary = planSummary
        )
        if (supplyState != null) {
            ProjectSupplySection(supplyState, onRefreshSupply)
        }
        if (canCreateSpecification) {
            Button(onClick = onCreateSpecification) { Text("Подготовить спецификацию и передать в снабжение") }
        }
        if (project.status == ProjectStatus.DRAFT && isOwner) {
            OpenProjectSection(
                openForm = openForm,
                error = openError,
                onOpenFormChange = onOpenFormChange,
                onOpen = onOpenProject
            )
        }

        if (summary != null) {
            OverviewTab(summary = summary, planSummary = planSummary)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1.15f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ProjectInfoSection(project = project)

                AttachmentsSection(
                    entityType = AttachmentEntityType.PROJECT,
                    entityId = project.id,
                    canWrite = canWriteAttachments,
                    readOnly = false
                )
            }

            Column(
                modifier = Modifier.weight(0.85f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                MembersSection(
                    project = project,
                    users = users,
                    canManageMembers = canManageMembers,
                    error = memberError,
                    onAddMember = onAddMember,
                    onRemoveMember = onRemoveMember
                )
            }
        }
    }
}

@Composable
private fun ProjectPassportStrip(
    project: ProjectDto,
    users: List<UserDto>,
    summary: org.example.project.dto.ProjectSummaryDto?,
    planSummary: org.example.project.dto.ProjectPlanSummaryDto?
) {
    val ownerName = project.members.find { it.userId == project.ownerId }?.fullName
        ?: users.find { it.id == project.ownerId }?.fullName
        ?: "Руководитель"
    val startStr = org.example.project.ui.theme.ErpFormat.dateRu(project.plannedStartAt)
    val endStr = org.example.project.ui.theme.ErpFormat.dateRu(project.plannedEndAt)
    val datesStr = if (startStr == "—" && endStr == "—") "Сроки не заданы" else "$startStr · $endStr"

    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Руководитель: $ownerName",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
                project.customer?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = "Заказчик: $it",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Сроки: $datesStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Участников: ${project.members.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (summary != null || planSummary != null) {
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    planSummary?.let { p ->
                        PillBadge(
                            text = "Этапы: ${p.completedStageCount}/${p.stageCount}",
                            accent = Brand.Indigo
                        )
                        if (p.openRiskCount > 0) {
                            PillBadge(
                                text = "Открытые риски: ${p.openRiskCount}",
                                accent = Brand.Amber
                            )
                        }
                    }
                    summary?.let { s ->
                        PillBadge(
                            text = "Задачи: ${s.completedTaskCount}/${s.taskCount}",
                            accent = Brand.Blue
                        )
                        if (s.openTaskCount > 0) {
                            PillBadge(
                                text = "В работе: ${s.openTaskCount}",
                                accent = Brand.Teal
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectSupplySection(state: ProjectsUiState, onRefresh: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text("Обеспечение проекта", style = MaterialTheme.typography.titleMedium)
        if (state.supplyLoading) Text("Загрузка обеспечения…")
        state.supplyError?.let { ErrorMessageCard(error = it) }
        state.supplyOverview?.let { overview ->
            if (overview.lines.isEmpty()) Text("Переданных в снабжение позиций пока нет.")
            overview.lines.forEach { line ->
                val stageAccent = when {
                    line.remainingToEnsureQuantity.toDoubleOrNull()?.let { it <= 0.0 } == true -> Brand.Mint
                    line.orderedQuantity.toDoubleOrNull()?.let { it > 0.0 } == true -> Brand.Blue
                    else -> Brand.Amber
                }
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = listOfNotNull(
                                    line.demandNumber?.takeIf { it.isNotBlank() }?.let { "Заявка $it" },
                                    "${line.nomenclatureCode} · ${line.nomenclatureName}"
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            PillBadge(
                                text = line.stageLabel,
                                accent = stageAccent,
                                filled = stageAccent == Brand.Mint
                            )
                        }
                        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Требуется: ${line.requiredQuantity} ${line.unit}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text("Резерв: ${line.reservedQuantity} ${line.unit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Заказано: ${line.orderedQuantity} ${line.unit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Поступило: ${line.receivedQuantity} ${line.unit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Ожидается: ${line.awaitingDeliveryQuantity} ${line.unit}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val rem = line.remainingToEnsureQuantity.toDoubleOrNull() ?: 0.0
                            Text(
                                text = "Ещё обеспечить: ${line.remainingToEnsureQuantity} ${line.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (rem > 0.0) Brand.Orange else Brand.Teal
                            )
                        }
                        Text(
                            text = "Следующий шаг: ${line.nextActorRole} — ${line.nextActionHint}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        line.stallReason?.takeIf { it.isNotBlank() }?.let {
                            Text("Причина задержки: $it", style = MaterialTheme.typography.labelSmall, color = Brand.Rose)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectTasksTab(
    tasks: List<TaskDto>,
    users: List<UserDto>,
    currentUserId: Long,
    isLoading: Boolean,
    error: org.example.project.dto.ApiError?,
    onRefresh: () -> Unit,
    onTaskClick: (TaskDto) -> Unit,
    modifier: Modifier = Modifier
) {
    var mineOnly by remember(currentUserId) { mutableStateOf(false) }
    val visibleTasks = if (mineOnly) tasks.filterMine(currentUserId) else tasks

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Задачи проекта · ${visibleTasks.size}",
                style = MaterialTheme.typography.titleMedium
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = mineOnly,
                    onClick = { mineOnly = !mineOnly },
                    label = { Text("Мои") }
                )
            }
        }

        error?.let {
            ErrorMessageCard(error = it)
        }

        when {
            isLoading && tasks.isEmpty() -> Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(4) { SkeletonLine(height = 74.dp) }
            }
            visibleTasks.isEmpty() -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                EmptyState(
                    title = if (tasks.isEmpty()) "В проекте пока нет задач" else "Среди задач проекта ваших нет",
                    text = if (tasks.isEmpty()) "Задачи, привязанные к проекту, появятся здесь"
                    else "Отключите фильтр «Мои», чтобы увидеть все задачи проекта",
                    glyph = ErpIconGlyph.Tasks,
                    accent = Brand.Blue
                )
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(visibleTasks, key = { it.id }) { task ->
                    TaskCard(
                        task = task,
                        users = users,
                        currentUserId = currentUserId,
                        onClick = { onTaskClick(task) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProjectHeader(project: ProjectDto, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = project.name,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
                overflow = TextOverflow.Ellipsis,
                maxLines = 2
            )
            StatusChip(status = project.status)
        }
        project.fullName?.takeIf { it.isNotBlank() && it != project.name }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun ProjectInfoSection(project: ProjectDto, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Паспорт проекта",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DetailRow(label = "Статус", value = project.status.localizedName())
                    DetailRow(label = "Тип", value = project.projectType?.localizedName() ?: "—")
                    DetailRow(label = "Приоритет", value = project.priority.localizedName())
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DetailRow(label = "Руководитель", value = ownerName(project))
                    DetailRow(label = "Заказчик", value = project.customer?.takeIf { it.isNotBlank() } ?: "—")
                    DetailRow(
                        label = "Сроки",
                        value = "${org.example.project.ui.theme.ErpFormat.dateRu(project.plannedStartAt)} · ${org.example.project.ui.theme.ErpFormat.dateRu(project.plannedEndAt)}"
                    )
                }
            }
            project.openingReason?.takeIf { it.isNotBlank() }?.let {
                DetailRow(label = "Причина открытия", value = it)
            }
            project.openedAt?.let {
                DetailRow(label = "Открыт", value = org.example.project.ui.theme.ErpFormat.dateRu(it))
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun OpenProjectSection(
    openForm: OpenProjectForm,
    error: org.example.project.dto.ApiError?,
    onOpenFormChange: (OpenProjectForm) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Открытие проекта",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = "Проект в статусе «Черновик». Укажите плановые даты и причину открытия.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )

            error?.let {
                ErrorMessageCard(error = it)
            }

            PlanDateFields(openForm.dates, required = true) {
                onOpenFormChange(openForm.copy(dates = it))
            }
            OutlinedTextField(
                value = openForm.openingReason,
                onValueChange = { onOpenFormChange(openForm.copy(openingReason = it)) },
                label = { Text("Причина открытия *") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            Button(
                onClick = onOpen,
                enabled = openForm.dates.complete && openForm.openingReason.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Открыть проект")
            }
        }
    }
}

@Composable
private fun MembersSection(
    project: ProjectDto,
    users: List<UserDto>,
    canManageMembers: Boolean,
    error: org.example.project.dto.ApiError?,
    onAddMember: (Long) -> Unit,
    onRemoveMember: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Команда проекта",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                PillBadge(
                    text = project.members.size.toString(),
                    accent = Brand.Indigo
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            error?.let {
                ErrorMessageCard(error = it)
            }

            if (project.members.isEmpty()) {
                Text(
                    text = "Участников пока нет.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                project.members.forEach { member ->
                    MemberRow(
                        fullName = member.fullName,
                        isOwner = member.userId == project.ownerId,
                        canRemove = canManageMembers && member.userId != project.ownerId,
                        onRemove = { onRemoveMember(member.userId) }
                    )
                }
            }

            if (canManageMembers) {
                val candidates = users.filter { user ->
                    project.members.none { it.userId == user.id }
                }
                if (candidates.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    AddMemberSelector(
                        candidates = candidates,
                        onAdd = onAddMember
                    )
                }
            }
        }
    }
}

@Composable
private fun MemberRow(
    fullName: String,
    isOwner: Boolean,
    canRemove: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val initials = fullName
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifEmpty { "?" }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (isOwner) Brand.Indigo.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isOwner) Brand.Indigo else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = fullName,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (isOwner) {
                PillBadge(text = "Руководитель", accent = Brand.Indigo)
            }
        }
        if (canRemove) {
            TextButton(onClick = onRemove) {
                Text("Удалить")
            }
        }
    }
}

@Composable
private fun AddMemberSelector(
    candidates: List<UserDto>,
    onAdd: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selected by remember { mutableStateOf<UserDto?>(candidates.firstOrNull()) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Добавить участника",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        UserDropdown(
            users = candidates,
            selected = selected,
            onSelect = { selected = it },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { selected?.let { onAdd(it.id) } },
            enabled = selected != null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Добавить")
        }
    }
}

@Composable
internal fun ownerName(project: ProjectDto): String {
    val owner = project.members.find { it.userId == project.ownerId }
    return owner?.fullName ?: "Руководитель"
}

/**
 * Карточка «следующего действия» по проекту (перенесено из supply2 ProjectNextActionCard).
 * Показывает один доминирующий шаг, ответственную роль и быстрый переход к нужному разделу.
 */
internal data class ProjectNextAction(
    val title: String,
    val explanation: String,
    val ownerLabel: String,
    val buttonText: String?,
    val targetTab: ProjectTab?,
    val accent: androidx.compose.ui.graphics.Color
)

internal fun buildProjectNextAction(
    project: ProjectDto,
    tasks: List<TaskDto>,
    tabsState: ProjectsUiState?
): ProjectNextAction {
    val openTasks = tasks.count {
        it.status != org.example.project.dto.TaskStatus.CLOSED &&
            it.status != org.example.project.dto.TaskStatus.CANCELLED
    }
    val openDemands = tabsState?.demands?.count {
        it.status != org.example.project.dto.DemandStatus.COVERED &&
            it.status != org.example.project.dto.DemandStatus.CANCELLED
    } ?: 0
    val openRisks = tabsState?.risks?.count {
        it.status == org.example.project.dto.ProjectRiskStatus.OPEN ||
            it.status == org.example.project.dto.ProjectRiskStatus.MITIGATING
    } ?: 0

    return when {
        project.status == ProjectStatus.CLOSED -> ProjectNextAction(
            title = "Проект закрыт",
            explanation = "Операционные действия по проекту завершены.",
            ownerLabel = "Система",
            buttonText = null,
            targetTab = null,
            accent = Brand.Slate
        )
        project.status == ProjectStatus.ON_HOLD -> ProjectNextAction(
            title = "Проект приостановлен",
            explanation = "Возобновите проект или пересмотрите активные задачи и риски.",
            ownerLabel = "РП",
            buttonText = "К обзору",
            targetTab = ProjectTab.OVERVIEW,
            accent = Brand.Amber
        )
        openRisks > 0 -> ProjectNextAction(
            title = "Разобрать активные риски ($openRisks)",
            explanation = "Есть открытые риски проекта, требующие мер реагирования.",
            ownerLabel = "РП",
            buttonText = "Открыть риски",
            targetTab = ProjectTab.RISKS,
            accent = Brand.Rose
        )
        openDemands > 0 -> ProjectNextAction(
            title = "Обеспечить потребности ($openDemands)",
            explanation = "По проекту есть открытые потребности в материалах.",
            ownerLabel = "Снабжение / РП",
            buttonText = "К потребностям",
            targetTab = ProjectTab.DEMANDS,
            accent = Brand.Amber
        )
        tasks.isEmpty() -> ProjectNextAction(
            title = "Добавить задачи проекта",
            explanation = "Декомпозируйте работы по этапам и назначьте исполнителей.",
            ownerLabel = "РП",
            buttonText = "К задачам",
            targetTab = ProjectTab.TASKS,
            accent = Brand.Indigo
        )
        openTasks > 0 -> ProjectNextAction(
            title = "Контроль выполнения задач (в работе: $openTasks)",
            explanation = "Отслеживайте сроки и статусы активных задач проекта.",
            ownerLabel = "РП / Исполнители",
            buttonText = "К задачам",
            targetTab = ProjectTab.TASKS,
            accent = Brand.Blue
        )
        else -> ProjectNextAction(
            title = "Все задачи выполнены — можно завершить проект",
            explanation = "Незакрытых задач и открытых потребностей не осталось.",
            ownerLabel = "РП",
            buttonText = "К обзору",
            targetTab = ProjectTab.OVERVIEW,
            accent = Brand.Teal
        )
    }
}

@Composable
private fun ProjectNextActionBanner(
    project: ProjectDto,
    tasks: List<TaskDto>,
    tabsState: ProjectsUiState?,
    onOpenTab: (ProjectTab) -> Unit
) {
    val action = buildProjectNextAction(project, tasks, tabsState)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = action.accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, action.accent.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Следующий шаг: ${action.title}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    PillBadge(text = action.ownerLabel, accent = action.accent)
                }
                Text(
                    text = action.explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val target = action.targetTab
            val btn = action.buttonText
            if (target != null && btn != null) {
                Spacer(Modifier.width(12.dp))
                OutlinedButton(onClick = { onOpenTab(target) }) {
                    Text(btn)
                }
            }
        }
    }
}
