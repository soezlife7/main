package io.github.soezlife7.schedulelist.schedule

import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** 노션을 연결하기 전에 화면을 확인하기 위한 가짜 일정. 앱을 다시 켜면 처음 상태로 돌아간다. */
class SampleScheduleRepository(private val today: LocalDate = LocalDate.now()) : ScheduleRepository {
    private val state = MutableStateFlow(sampleItems(today))

    override val items: Flow<List<ScheduleItem>> = state

    override suspend fun setDone(id: String, done: Boolean) =
        setStatus(id, if (done) ScheduleStatus.DONE else ScheduleStatus.TODO)

    override suspend fun setStatus(id: String, status: ScheduleStatus) = change(id) { it.copy(status = status) }

    override suspend fun setPriority(id: String, priority: String?) = change(id) { it.copy(priority = priority) }

    override suspend fun add(new: NewSchedule): ScheduleItem {
        val item = ScheduleItem(
            id = "sample-${UUID.randomUUID()}",
            title = new.title.trim(),
            start = new.start,
            end = new.end,
            priority = new.priority,
        )
        state.update { it + item }
        return item
    }

    private val memoState = MutableStateFlow(sampleMemos(today))

    override val memos: Flow<List<Memo>> = memoState

    /** 예시 메모에는 처음부터 본문이 있다. */
    override suspend fun loadMemo(id: String) = Unit

    override suspend fun addMemo(new: NewMemo): Memo {
        val memo = Memo("sample-${UUID.randomUUID()}", new.title, today, body = new.body)
        memoState.update { listOf(memo) + it }
        return memo
    }

    override suspend fun setMemoDone(id: String, done: Boolean) =
        memoState.update { memos -> memos.map { if (it.id == id) it.copy(isDone = done) else it } }

    override suspend fun updateMemo(old: Memo, new: NewMemo) = memoState.update { memos ->
        memos.map { if (it.id == old.id) it.copy(title = new.title, body = new.body) else it }
    }

    override suspend fun deleteMemo(id: String) = memoState.update { memos -> memos.filter { it.id != id } }

    private fun change(id: String, change: (ScheduleItem) -> ScheduleItem) =
        state.update { items -> items.map { if (it.id == id) change(it) else it } }
}

private fun sampleMemos(today: LocalDate) = listOf(
    Memo("m1", "예시: 책에서 본 문장", today, body = "천천히 가도 멈추지 않으면 된다.\n\n• 다음에 읽을 책 찾기\n• 친구에게 빌려주기"),
    Memo("m2", "예시: 선물 아이디어", today.minusDays(4), body = "머그컵이나 작은 화분"),
    Memo("m3", "예시: 전시회 이름 찾기", today.minusDays(6), isDone = true, body = ""),
)

private fun sampleItems(today: LocalDate) = listOf(
    ScheduleItem("1", "예시: 도서관 책 반납", start = today.minusDays(3), priority = "높음", step = "예시 단계"),
    ScheduleItem(
        id = "2",
        title = "예시: 여행 짐 싸기",
        status = ScheduleStatus.IN_PROGRESS,
        start = today.minusDays(1),
        end = today,
        memo = "충전기와 우산 챙기기",
    ),
    ScheduleItem("3", "예시: 화분 물 주기", start = today, priority = "높음", project = "예시 사업", step = "예시 단계", assignee = "김예시"),
    ScheduleItem("4", "예시: 자전거 점검", ScheduleStatus.WAITING, start = today.plusDays(9)),
    ScheduleItem(
        id = "5",
        title = "예시: 사진 정리",
        start = today.plusDays(14),
        end = today.plusDays(16),
        memo = "앨범별로 나누기",
    ),
    ScheduleItem("6", "예시: 새 요리 배우기", memo = "날짜를 아직 정하지 않은 일정"),
    ScheduleItem("7", "예시: 영화 예매", ScheduleStatus.DONE, start = today.minusDays(2)),
)
