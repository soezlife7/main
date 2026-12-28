package io.github.soezlife7.schedulelist.schedule

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** 노션을 연결하기 전에 화면을 확인하기 위한 가짜 일정. 앱을 다시 켜면 처음 상태로 돌아간다. */
class SampleScheduleRepository(today: LocalDate = LocalDate.now()) : ScheduleRepository {
    private val state = MutableStateFlow(sampleItems(today))

    override val items: Flow<List<ScheduleItem>> = state

    override suspend fun setDone(id: String, done: Boolean) {
        state.update { items ->
            items.map { item ->
                if (item.id != id) {
                    item
                } else {
                    item.copy(status = if (done) ScheduleStatus.DONE else ScheduleStatus.TODO)
                }
            }
        }
    }

    override suspend fun add(new: NewSchedule) {
        state.update { items ->
            items + ScheduleItem(
                id = "sample-${items.size + 1}",
                title = new.title.trim(),
                start = new.start,
                end = new.end,
                priority = new.priority,
            )
        }
    }
}

private fun sampleItems(today: LocalDate) = listOf(
    ScheduleItem("1", "예시: 도서관 책 반납", start = today.minusDays(3), priority = "높음"),
    ScheduleItem(
        id = "2",
        title = "예시: 여행 짐 싸기",
        status = ScheduleStatus.IN_PROGRESS,
        start = today.minusDays(1),
        end = today,
        memo = "충전기와 우산 챙기기",
    ),
    ScheduleItem("3", "예시: 화분 물 주기", start = today, priority = "보통"),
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
