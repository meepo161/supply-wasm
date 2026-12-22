package org.example.project.ui.projects

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import org.example.project.dto.ProjectDto
import org.example.project.ui.theme.DateValueFormat
import org.example.project.ui.theme.ErpDateField
import org.example.project.ui.theme.SelectableText as Text

data class PlanDates(
    val start: String = "",
    val end: String = "",
    val startValid: Boolean = true,
    val endValid: Boolean = true
) {
    val reversed get() = start.isNotBlank() && end.isNotBlank() && end.take(10) < start.take(10)
    val valid get() = startValid && endValid && !reversed
    val complete get() = valid && start.isNotBlank() && end.isNotBlank()

    companion object {
        fun from(project: ProjectDto) = PlanDates(project.plannedStartAt.orEmpty(), project.plannedEndAt.orEmpty())
    }
}

@Composable
internal fun PlanDateFields(dates: PlanDates, required: Boolean, onChange: (PlanDates) -> Unit) {
    val suffix = if (required) " *" else ""
    ErpDateField(
        value = dates.start,
        onValueChange = { onChange(dates.copy(start = it, startValid = true)) },
        label = "Плановое начало$suffix",
        modifier = Modifier.fillMaxWidth(),
        format = DateValueFormat.START_OF_DAY_UTC,
        onValidityChange = { onChange(dates.copy(startValid = it)) }
    )
    ErpDateField(
        value = dates.end,
        onValueChange = { onChange(dates.copy(end = it, endValid = true)) },
        label = "Плановое завершение$suffix",
        modifier = Modifier.fillMaxWidth(),
        format = DateValueFormat.START_OF_DAY_UTC,
        onValidityChange = { onChange(dates.copy(endValid = it)) }
    )
    if (dates.startValid && dates.endValid && dates.reversed) {
        Text("Дата завершения не может быть раньше начала", color = MaterialTheme.colorScheme.error)
    }
}
