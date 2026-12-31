package io.github.soezlife7.schedulelist.schedule

import java.io.Serializable
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

interface ScheduleRepository {
    val items: Flow<List<ScheduleItem>>

    /** 완료를 풀면 완료하기 전의 상태로 돌아간다. */
    suspend fun setDone(id: String, done: Boolean)

    suspend fun setStatus(id: String, status: ScheduleStatus)

    /** null이면 우선순위를 비운다. */
    suspend fun setPriority(id: String, priority: String?)

    /** 저장이 확인된 뒤에 돌아온다. 실패하면 예외를 던진다. */
    suspend fun add(new: NewSchedule): ScheduleItem

    /** 최근에 만든 메모부터 */
    val memos: Flow<List<Memo>>

    /** 메모 본문을 받아 [memos]에 넣는다. 실패하면 예외를 던진다. */
    suspend fun loadMemo(id: String)

    /** 저장이 확인된 뒤에 돌아온다. 실패하면 예외를 던진다. */
    suspend fun addMemo(new: NewMemo): Memo

    suspend fun setMemoDone(id: String, done: Boolean)

    /** [old]는 고치기 시작할 때의 메모다. 저장이 확인된 뒤에 돌아온다. 실패하면 예외를 던진다. */
    suspend fun updateMemo(old: Memo, new: NewMemo)

    /** 노션 휴지통으로 옮긴다. 실패하면 예외를 던진다. */
    suspend fun deleteMemo(id: String)
}

/** 접거나 펼칠 때 입력하던 내용을 저장해야 해서 Serializable이다. */
data class NewSchedule(
    val title: String,
    val start: LocalDate? = null,
    val end: LocalDate? = null,
    val priority: String? = null,
) : Serializable {
    val isValid: Boolean
        get() = title.isNotBlank() && (end == null || (start != null && end >= start))
}

val Priorities = listOf("높음", "보통", "낮음")
