package io.github.soezlife7.schedulelist.schedule

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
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

/** 위젯 탭. 노션 보기와 같아서, 이번 주에 있다가 이미 끝난 일정은 이번 주와 지연에 모두 들어간다. */
enum class ScheduleTab { THIS_WEEK, OVERDUE, NO_DATE }

/** 마지막 날에서 지난 날수. 아직 지나지 않았거나 날짜가 없으면 0이다. */
fun ScheduleItem.daysLate(today: LocalDate): Int =
    lastDay?.let { ChronoUnit.DAYS.between(it, today).toInt().coerceAtLeast(0) } ?: 0

/** 완료한 일정도 포함한다. 방금 체크한 줄이 그 자리에 남아야 다시 풀 수 있다. */
fun itemsIn(tab: ScheduleTab, items: List<ScheduleItem>, today: LocalDate): List<ScheduleItem> {
    val sunday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    val saturday = sunday.plusDays(6)
    return items.filter { item ->
        when (tab) {
            ScheduleTab.THIS_WEEK -> item.start != null && item.start <= saturday && item.lastDay!! >= sunday
            ScheduleTab.OVERDUE -> item.daysLate(today) > 0
            ScheduleTab.NO_DATE -> item.start == null
        }
    }.sortedWith(compareBy(nullsLast()) { it.start })
}
