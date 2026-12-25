package org.supply.planning.internal

import org.supply.platform.error.ValidationException
import org.supply.planning.api.ContractPointDto
import org.supply.planning.api.ContractStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToLong

/**
 * Working-day calendar and normative milestone computation for contract schedules (docs/rewrite/08 U016, 12).
 */
object ContractCalendar {

    val POINT_NAMES: List<String> = listOf("Старт", "Защита", "Закупка", "Сборка", "Отгрузка")
    val DEFAULT_PERCENTAGES: List<Int> = listOf(0, 20, 45, 80, 100)
    const val DEFAULT_WARNING_DAYS: Int = 5

    fun validatePercentages(percentages: List<Int>) {
        if (percentages.size != 5) {
            throw ValidationException("График договора должен содержать ровно 5 процентов для точек")
        }
        if (percentages.first() != 0 || percentages.last() != 100) {
            throw ValidationException("Первая точка должна иметь 0%, последняя — 100%")
        }
        for (i in 1 until percentages.size) {
            if (percentages[i] < percentages[i - 1]) {
                throw ValidationException("Проценты точек графика должны быть неубывающими")
            }
        }
    }

    /**
     * Computes 5 planned dates between start and due according to percentages.
     * Intermediate points snap backward to Friday if falling on a weekend, while never exceeding due or dropping below previous.
     */
    fun computePlannedDates(start: LocalDate, due: LocalDate, percentages: List<Int> = DEFAULT_PERCENTAGES): List<LocalDate> {
        validatePercentages(percentages)
        if (due.isBefore(start)) {
            throw ValidationException("Дата окончания договора не может быть раньше даты старта")
        }
        val totalDays = ChronoUnit.DAYS.between(start, due)
        val result = mutableListOf<LocalDate>()
        for (i in percentages.indices) {
            val pct = percentages[i]
            val raw = when (i) {
                0 -> start
                percentages.lastIndex -> due
                else -> {
                    val offset = ((totalDays * pct) / 100.0).roundToLong()
                    var candidate = start.plusDays(offset)
                    if (candidate.dayOfWeek == DayOfWeek.SATURDAY) candidate = candidate.minusDays(1)
                    if (candidate.dayOfWeek == DayOfWeek.SUNDAY) candidate = candidate.minusDays(2)
                    val prev = result.last()
                    if (candidate.isBefore(prev)) prev else if (candidate.isAfter(due)) due else candidate
                }
            }
            result.add(raw)
        }
        return result
    }

    /**
     * Status priority per docs/rewrite/08 U016: OVERDUE -> SOON -> ON_TRACK -> CLOSED.
     */
    fun computeStatus(points: List<ContractPointDto>, today: LocalDate, warningDays: Int): Pair<ContractStatus, Int?> {
        val nextPoint = points
            .sortedBy { it.position }
            .firstOrNull { it.actual == null }
            ?: return ContractStatus.CLOSED to null

        val plannedDate = LocalDate.parse(nextPoint.planned)
        val status = when {
            plannedDate.isBefore(today) -> ContractStatus.OVERDUE
            !plannedDate.isAfter(today.plusDays(warningDays.toLong())) -> ContractStatus.SOON
            else -> ContractStatus.ON_TRACK
        }
        return status to nextPoint.position
    }

    fun weekBounds(today: LocalDate): Pair<LocalDate, LocalDate> {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sunday = monday.plusDays(6)
        return monday to sunday
    }
}
