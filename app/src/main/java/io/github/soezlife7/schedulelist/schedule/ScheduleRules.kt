package io.github.soezlife7.schedulelist.schedule

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class ScheduleSection { OVERDUE, THIS_WEEK, LATER, NO_DATE, DONE }

/** 노션 Schedule List 보기와 같은 규칙: 한 주는 일요일에 시작하고, 마지막 날이 지난 미완료 일정은 지연이다. */
fun ScheduleItem.sectionOn(today: LocalDate): ScheduleSection {
    if (isDone) return ScheduleSection.DONE
    val first = start ?: return ScheduleSection.NO_DATE
    val last = end ?: first
    val saturday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
    return when {
        last < today -> ScheduleSection.OVERDUE
        first <= saturday -> ScheduleSection.THIS_WEEK
        else -> ScheduleSection.LATER
    }
}

/** 비어 있는 묶음은 빼고, 화면에 보일 순서대로 돌려준다. */
fun groupBySection(
    items: List<ScheduleItem>,
    today: LocalDate,
): List<Pair<ScheduleSection, List<ScheduleItem>>> {
    val groups = items.groupBy { it.sectionOn(today) }
    return ScheduleSection.entries.mapNotNull { section ->
        groups[section]?.let { found ->
            section to found.sortedWith(compareBy(nullsLast()) { it.start })
        }
    }
}
