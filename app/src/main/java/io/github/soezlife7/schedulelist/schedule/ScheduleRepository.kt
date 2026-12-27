package io.github.soezlife7.schedulelist.schedule

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

interface ScheduleRepository {
    val items: Flow<List<ScheduleItem>>

    suspend fun setDone(id: String, done: Boolean)

    /** 저장이 확인된 뒤에 돌아온다. 실패하면 예외를 던진다. */
    suspend fun add(new: NewSchedule)
}

data class NewSchedule(
    val title: String,
    val start: LocalDate? = null,
    val end: LocalDate? = null,
    val priority: String? = null,
) {
    val isValid: Boolean
        get() = title.isNotBlank() && (end == null || (start != null && end >= start))
}

val Priorities = listOf("높음", "보통", "낮음")
