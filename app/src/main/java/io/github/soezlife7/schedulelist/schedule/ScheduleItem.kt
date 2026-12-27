package io.github.soezlife7.schedulelist.schedule

import java.time.LocalDate

enum class ScheduleStatus(val label: String) {
    TODO("할 일"),
    IN_PROGRESS("진행 중"),
    WAITING("대기"),
    DONE("완료"),
}

data class ScheduleItem(
    val id: String,
    val title: String,
    val status: ScheduleStatus = ScheduleStatus.TODO,
    val start: LocalDate? = null,
    /** 기간 일정의 마지막 날. 하루짜리 일정이면 null이다. */
    val end: LocalDate? = null,
    val priority: String? = null,
    val memo: String = "",
) {
    val isDone: Boolean get() = status == ScheduleStatus.DONE

    val lastDay: LocalDate? get() = end ?: start
}
