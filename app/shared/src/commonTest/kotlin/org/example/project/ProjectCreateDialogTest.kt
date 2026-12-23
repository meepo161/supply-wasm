package org.example.project

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.example.project.dto.ProjectType
import org.example.project.ui.projects.ProjectCreateForm
import org.example.project.ui.projects.canSubmitProjectCreate

class ProjectCreateDialogTest {
    private val validForm = ProjectCreateForm(
        name = "Новый проект",
        projectType = ProjectType.INTERNAL,
        ownerId = 42L
    )

    @Test
    fun `invalid date input blocks create even when form still has previous date`() {
        val form = validForm.copy(plannedStartAt = "2027-01-15")

        assertFalse(canSubmitProjectCreate(form, startValid = false, endValid = true))
        assertTrue(canSubmitProjectCreate(form, startValid = true, endValid = true))
    }

    @Test
    fun `empty dates remain allowed for a draft`() {
        assertTrue(canSubmitProjectCreate(validForm, startValid = true, endValid = true))
    }
}
