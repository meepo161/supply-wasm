package org.example.project.ui.projects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import org.example.project.dto.hasPermission
import org.example.project.ui.conversations.ConversationViewModel

@Composable
fun ProjectsScreen(
    currentUser: org.example.project.dto.UserDto,
    viewModel: ProjectViewModel,
    conversationViewModel: ConversationViewModel,
    // Единый колбэк: задача из любой вкладки проекта открывается в разделе задач.
    onOpenTask: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    var showContracts by remember { mutableStateOf(state.requestedContract != null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showSpecification by remember(state.selectedProject?.id) { mutableStateOf(false) }

    LaunchedEffect(state.selectedProject) {
        if (showCreateDialog && state.selectedProject != null) {
            showCreateDialog = false
        }
    }

    // Проектное обсуждение: get-or-create на сервере при выборе проекта,
    // при смене/закрытии проекта панель сбрасывается, чужие сообщения не показываются.
    LaunchedEffect(state.selectedProject?.id) {
        val projectId = state.selectedProject?.id
        if (projectId != null) {
            conversationViewModel.openProjectChat(projectId)
        } else {
            conversationViewModel.closeConversation()
        }
    }

    val selected = state.selectedProject
    if (selected != null) {
        ProjectDetailScreen(
            project = selected,
            currentUser = currentUser,
            users = state.users,
            detailLoading = state.detailLoading,
            openError = state.openError,
            closeError = state.closeError,
            isClosing = state.isClosing,
            memberError = state.memberError,
            openForm = state.openForm,
            activeTab = state.selectedTab,
            // Задачи проекта показываем только когда снимок задач и выбранный проект совпадают.
            projectTasks = if (state.projectTasksProjectId == selected.id) state.projectTasks else emptyList(),
            projectTasksLoading = state.projectTasksLoading || state.projectTasksProjectId != selected.id,
            projectTasksError = if (state.projectTasksProjectId == selected.id) state.projectTasksError else null,
            onTabChange = viewModel::selectTab,
            onRefreshTasks = { viewModel.loadProjectTasks(selected.id) },
            onOpenTask = onOpenTask,
            conversationViewModel = conversationViewModel,
            onOpenReasonChange = { viewModel.updateOpenForm(state.openForm.copy(openingReason = it)) },
            onOpenProject = { viewModel.openProject(selected) },
            onCloseProject = { viewModel.closeProject(selected, it) },
            onAddMember = { viewModel.addMember(selected.id, it) },
            onRemoveMember = { viewModel.removeMember(selected.id, it) },
            onBack = viewModel::backToList,
            modifier = modifier,
            tabsState = state,
            onRefreshSupply = { viewModel.loadSupplyOverview(selected.id) },
            onCreateSpecification = { showSpecification = true },
            onTabSelected = viewModel::selectTab,
            onTabRefresh = { viewModel.loadTab() },
            onTaskStatusFilter = viewModel::filterTasks,
            // План может менять владелец проекта или держатель projects:manage_plan;
            // сервер проверяет это повторно, здесь решается только видимость кнопок.
            canManagePlan = selected.ownerId == currentUser.id ||
                currentUser.hasPermission("projects", "manage_plan"),
            onRiskFilter = viewModel::filterRisks,
            planActions = ProjectPlanActions(
                onCreateStage = viewModel::createStage,
                onStartStage = viewModel::startStage,
                onCompleteStage = viewModel::completeStage,
                onCancelStage = viewModel::cancelStage,
                onDeleteStage = viewModel::deleteStage,
                onCreateMilestone = viewModel::createMilestone,
                onReachMilestone = viewModel::reachMilestone,
                onMissMilestone = viewModel::missMilestone,
                onCreateRisk = viewModel::createRisk,
                onMitigateRisk = viewModel::mitigateRisk,
                onReopenRisk = viewModel::reopenRisk,
                onCloseRisk = viewModel::closeRisk,
                onDeleteRisk = viewModel::deleteRisk,
                onDismissError = viewModel::dismissPlanError
            )
        )
        if (showSpecification) {
            ProjectSpecificationDialog(
                project = selected,
                onDismiss = { showSpecification = false },
                onSent = {
                    showSpecification = false
                    viewModel.loadSupplyOverview(selected.id)
                }
            )
        }
    } else if (showContracts) {
        ContractBoard(currentUser, state.projects, { showContracts = false }, viewModel::loadProjects,
            viewModel::selectProject, modifier, state.requestedContract) { viewModel.requestContract(null) }
    } else {
        ProjectListScreen(
            onContracts = { showContracts = true },
            projects = state.projects,
            isLoading = state.isLoading,
            error = state.error,
            onProjectClick = viewModel::selectProject,
            onCreateClick = {
                if (state.createForm.ownerId == null) {
                    viewModel.updateCreateForm(state.createForm.copy(ownerId = currentUser.id))
                }
                showCreateDialog = true
            },
            onRefresh = viewModel::loadProjects,
            modifier = modifier
        )
    }

    if (showCreateDialog) {
        ProjectCreateDialog(
            form = state.createForm,
            users = state.users,
            currentUser = currentUser,
            error = state.createError,
            onFormChange = viewModel::updateCreateForm,
            onCreate = viewModel::createProject,
            onDismiss = { showCreateDialog = false }
        )
    }
}
