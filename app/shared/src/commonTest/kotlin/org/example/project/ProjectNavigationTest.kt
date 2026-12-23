package org.example.project

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.example.project.dto.ProjectDto
import org.example.project.dto.ProjectPriority
import org.example.project.dto.ProjectStatus
import org.example.project.ui.projects.ProjectsUiState
import org.example.project.ui.projects.clearSelectedProjectForNavigation

class ProjectNavigationTest {
    @Test
    fun `navigation clears previous card before loading project by id`() {
        val previous = ProjectDto(
            id = 7L,
            number = "P-2027-00007",
            name = "Старый проект",
            fullName = null,
            description = null,
            projectType = null,
            customer = null,
            status = ProjectStatus.DRAFT,
            ownerId = 1L,
            departmentId = null,
            priority = ProjectPriority.NORMAL,
            plannedStartAt = null,
            plannedEndAt = null,
            createdBy = 1L,
            version = 0L,
            members = emptyList()
        )

        val state = ProjectsUiState(selectedProject = previous)
            .clearSelectedProjectForNavigation()

        assertNull(state.selectedProject)
        assertEquals(emptyList(), state.tasks)
    }
}
