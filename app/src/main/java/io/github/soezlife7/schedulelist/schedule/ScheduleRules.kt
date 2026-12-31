package io.github.soezlife7.schedulelist.schedule

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * 앱과 위젯의 탭. 메모는 일정이 아니라 노션 "메모" 데이터베이스를 보여준다.
 * 나머지는 노션 Schedule List 보기와 같은 규칙을 쓴다.
 * 한 주는 일요일에 시작하고, 마지막 날이 지난 미완료 일정은 지연이다. 이번 주에 있다가 이미 끝난 일정은 이번 주와 지연에 모두 들어간다.
 */
enum class ScheduleTab { MEMO, THIS_WEEK, OVERDUE, NO_DATE }

/** 마지막 날에서 지난 날수. 아직 지나지 않았거나 날짜가 없으면 0이다. */
fun ScheduleItem.daysLate(today: LocalDate): Int =
    lastDay?.let { ChronoUnit.DAYS.between(it, today).toInt().coerceAtLeast(0) } ?: 0

/** 완료한 일정도 포함한다. 방금 체크한 줄이 그 자리에 남아야 다시 풀 수 있다. */
fun itemsIn(tab: ScheduleTab, items: List<ScheduleItem>, today: LocalDate): List<ScheduleItem> {
    val sunday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    val saturday = sunday.plusDays(6)
    return items.filter { item ->
        when (tab) {
            ScheduleTab.MEMO -> false
            ScheduleTab.THIS_WEEK -> item.start != null && item.start <= saturday && item.lastDay!! >= sunday
            ScheduleTab.OVERDUE -> item.daysLate(today) > 0
            ScheduleTab.NO_DATE -> item.start == null
        }
    }.sortedWith(compareBy(nullsLast()) { it.start })
}

/** 이번 주 토요일보다 늦게 시작해 어느 탭에도 들지 않는 일정 */
fun itemsAfterThisWeek(items: List<ScheduleItem>, today: LocalDate): List<ScheduleItem> {
    val saturday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY))
    return items.filter { it.start != null && it.start > saturday }.sortedBy { it.start }
}

/** 이 일정을 볼 수 있는 탭. 이번 주 이후 일정은 이번 주 탭 아래쪽에 나온다. */
fun ScheduleItem.homeTab(today: LocalDate): ScheduleTab = when {
    start == null -> ScheduleTab.NO_DATE
    daysLate(today) > 0 -> ScheduleTab.OVERDUE
    else -> ScheduleTab.THIS_WEEK
}
