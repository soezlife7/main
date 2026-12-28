package io.github.soezlife7.schedulelist.schedule

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduleRulesTest {
    // 2026-12-30은 수요일. 이 주는 12월 27일(일)부터 1월 2일(토)까지다.
    private val today = LocalDate.of(2026, 12, 30)

    private fun section(
        start: LocalDate?,
        end: LocalDate? = null,
        status: ScheduleStatus = ScheduleStatus.TODO,
        on: LocalDate = today,
    ) = ScheduleItem("id", "제목", status, start, end).sectionOn(on)

    @Test
    fun `마지막 날이 지난 미완료 일정은 지연이다`() {
        assertEquals(ScheduleSection.OVERDUE, section(today.minusDays(1)))
        assertEquals(ScheduleSection.OVERDUE, section(today.minusDays(5), today.minusDays(1)))
    }

    @Test
    fun `오늘 끝나거나 진행 중인 기간 일정은 지연이 아니다`() {
        assertEquals(ScheduleSection.THIS_WEEK, section(today))
        assertEquals(ScheduleSection.THIS_WEEK, section(today.minusDays(5), today))
    }

    @Test
    fun `이번 주는 토요일에 끝난다`() {
        val saturday = LocalDate.of(2027, 1, 2)
        assertEquals(ScheduleSection.THIS_WEEK, section(saturday))
        assertEquals(ScheduleSection.LATER, section(saturday.plusDays(1)))
    }

    @Test
    fun `일요일에는 새로운 주가 시작된다`() {
        val sunday = LocalDate.of(2026, 12, 27)
        assertEquals(ScheduleSection.THIS_WEEK, section(sunday.plusDays(6), on = sunday))
        assertEquals(ScheduleSection.LATER, section(sunday.plusDays(7), on = sunday))
    }

    @Test
    fun `날짜가 없으면 날짜 없음이고 완료가 가장 먼저다`() {
        assertEquals(ScheduleSection.NO_DATE, section(null))
        assertEquals(ScheduleSection.DONE, section(null, status = ScheduleStatus.DONE))
        assertEquals(ScheduleSection.DONE, section(today.minusDays(9), status = ScheduleStatus.DONE))
    }

    @Test
    fun `빈 묶음은 빼고 날짜순으로 보여준다`() {
        val late = ScheduleItem("late", "나중", start = today.plusDays(2))
        val soon = ScheduleItem("soon", "먼저", start = today)
        val undated = ScheduleItem("undated", "날짜 없음")
        assertEquals(
            listOf(
                ScheduleSection.THIS_WEEK to listOf(soon, late),
                ScheduleSection.NO_DATE to listOf(undated),
            ),
            groupBySection(listOf(undated, late, soon), today),
        )
    }

    @Test
    fun `이번 주에 이미 끝난 일정은 이번 주와 지연 탭에 모두 나온다`() {
        val ended = ScheduleItem("ended", "끝남", start = today.minusDays(2), end = today.minusDays(1))
        val old = ScheduleItem("old", "지난주", start = LocalDate.of(2026, 12, 26))
        val next = ScheduleItem("next", "다음 주", start = LocalDate.of(2027, 1, 3))
        val undated = ScheduleItem("undated", "날짜 없음")
        val all = listOf(undated, next, ended, old)
        assertEquals(listOf(ended), itemsIn(ScheduleTab.THIS_WEEK, all, today))
        assertEquals(listOf(old, ended), itemsIn(ScheduleTab.OVERDUE, all, today))
        assertEquals(listOf(undated), itemsIn(ScheduleTab.NO_DATE, all, today))
    }

    @Test
    fun `지난 날수는 마지막 날부터 센다`() {
        assertEquals(1, ScheduleItem("a", "a", start = today.minusDays(4), end = today.minusDays(1)).daysLate(today))
        assertEquals(0, ScheduleItem("b", "b", start = today).daysLate(today))
        assertEquals(0, ScheduleItem("c", "c").daysLate(today))
    }
}
