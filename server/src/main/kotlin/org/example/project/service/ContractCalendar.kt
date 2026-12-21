package org.example.project.service

import org.example.project.dto.ContractStatus
import org.example.project.exception.ValidationException
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

internal object ContractCalendar {
    val zone: ZoneId = ZoneId.of("Europe/Moscow")
    val names = listOf("Старт договора", "Защита проекта", "Закупка", "Сборка", "Отгрузка")

    fun parse(value: String?): LocalDate = try {
        LocalDate.parse(value.orEmpty()).also {
            if (it.year !in 1..9999) throw ValidationException("Проверьте год")
        }
    } catch (_: DateTimeParseException) {
        throw ValidationException("Проверьте дату. Формат ГГГГ-ММ-ДД")
    }

    fun plan(start: LocalDate, due: LocalDate, percentages: List<Int>): List<LocalDate> {
        if (due < start) throw ValidationException("Срок сдачи раньше даты договора")
        if (percentages.size != names.size || percentages.first() < 0 ||
            percentages.last() != 100 || !percentages.zipWithNext().all { (a, b) -> a < b }
        ) throw ValidationException("Нужны пять возрастающих нормативов от 0 до 100%, последний — 100%")
        val days = ChronoUnit.DAYS.between(start, due)
        return percentages.map { start.plusDays((days * it + 50) / 100) }
    }

    fun status(due: LocalDate?, warning: Int, today: LocalDate): ContractStatus = when {
        due == null -> ContractStatus.CLOSED
        due < today -> ContractStatus.OVERDUE
        due <= today.plusDays(warning.toLong()) -> ContractStatus.SOON
        else -> ContractStatus.ON_TRACK
    }
}
