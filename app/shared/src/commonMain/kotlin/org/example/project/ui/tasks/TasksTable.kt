package org.example.project.ui.tasks

import org.example.project.ui.tables.GridLabel
import org.example.project.ui.home.isOpen
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.unchil.un7datagrid.Un7KCMPDataGridConfig
import org.example.project.dto.TaskDto
import org.example.project.dto.TaskPriority
import org.example.project.dto.TaskStatus
import org.example.project.dto.UserDto
import org.example.project.dto.ProjectDto
import org.example.project.ui.home.currentIsoDate
import org.example.project.ui.tables.PersistentDataGrid
import org.example.project.ui.theme.ErpFormat
import org.example.project.ui.theme.PillBadge

internal fun TaskDto.registryDeadline(todayIso: String): String =
    if (isOpen()) ErpFormat.deadlineLabel(dueDate, todayIso) else ErpFormat.dateRu(dueDate)

@Composable
fun TasksTable(
    tasks: List<TaskDto>,
    users: List<UserDto>,
    projects: List<ProjectDto> = emptyList(),
    onTaskClick: (TaskDto) -> Unit,
    modifier: Modifier = Modifier
) {
    val todayIso = currentIsoDate()
    val data = mapOf(
        "Задача" to tasks.map { GridLabel(it.title, it.number) },
        "Статус" to tasks.map { it.status.localizedName() },
        "Приоритет" to tasks.map { if (it.priority == TaskPriority.NORMAL) "—" else it.priority.localizedName() },
        "Исполнитель" to tasks.map { task -> task.assigneeId?.let { userName(users, it) } ?: "—" },
        "Проект" to tasks.map { task ->
            task.projectId?.let { id ->
                projects.find { it.id == id }?.name ?: "Проект #$id"
            } ?: "—"
        },
        "Срок" to tasks.map { it.registryDeadline(todayIso) }
    )

    PersistentDataGrid(
        data = data,
        modifier = modifier,
        tableKey = "tasks-registry",
        config = Un7KCMPDataGridConfig(
            isUsableHaptic = false,
            isVisibilityRowNumber = false,
            pageSizeList = listOf("20", "50", "100"),
            defaultPageSizeListIndex = 0
        ),
        onClick = { selected ->
            selected.firstOrNull()?.first?.let { index ->
                tasks.getOrNull(index)?.let(onTaskClick)
            }
        }
    )
}

@Composable
fun TaskStatusChip(status: TaskStatus, modifier: Modifier = Modifier) {
    PillBadge(
        text = status.localizedName(),
        accent = status.accentColor(),
        modifier = modifier
    )
}

internal fun userName(users: List<UserDto>, userId: Long): String =
    users.find { it.id == userId }?.fullName ?: "Сотрудник"
