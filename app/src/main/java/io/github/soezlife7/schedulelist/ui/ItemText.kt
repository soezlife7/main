package io.github.soezlife7.schedulelist.ui

import android.content.res.Resources
import io.github.soezlife7.schedulelist.R
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleStatus
import io.github.soezlife7.schedulelist.schedule.ScheduleTab
import io.github.soezlife7.schedulelist.schedule.daysLate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val DayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("M월 d일 E", Locale.KOREAN)
val WeekdayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("E", Locale.KOREAN)

val TabTitles = listOf(
    ScheduleTab.MEMO to R.string.section_memo,
    ScheduleTab.THIS_WEEK to R.string.section_this_week,
    ScheduleTab.OVERDUE to R.string.section_overdue,
    ScheduleTab.NO_DATE to R.string.section_no_date,
)

/** 목록에서 제목 아래에 나오는 한 줄. 앱과 위젯이 함께 쓴다. */
fun ScheduleItem.metaText(resources: Resources, today: LocalDate): String {
    val late = !isDone && daysLate(today) > 0
    return listOfNotNull(
        end?.takeIf { it != start && !late }?.let { resources.getString(R.string.widget_until, it.format(DayFormat)) },
        status.label.takeIf { status != ScheduleStatus.TODO },
        step,
        project,
    ).joinToString(" · ").ifEmpty { status.label }
}

fun ScheduleItem.dateText(resources: Resources): String {
    val first = start ?: return resources.getString(R.string.no_date)
    val last = end?.takeIf { it != first } ?: return first.format(DayFormat)
    return resources.getString(R.string.date_range, first.format(DayFormat), last.format(DayFormat))
}
