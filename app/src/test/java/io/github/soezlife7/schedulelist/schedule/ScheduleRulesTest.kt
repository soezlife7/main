package io.github.soezlife7.schedulelist.schedule

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduleRulesTest {
    // 2026-12-30은 수요일. 이 주는 12월 27일(일)부터 1월 2일(토)까지다.
    private val today = LocalDate.of(2026, 12, 30)

    @Test
    fun `이번 주는 토요일에 끝나고 그다음은 이후로 모인다`() {
        val saturday = ScheduleItem("sat", "토", start = LocalDate.of(2027, 1, 2))
        val sunday = ScheduleItem("sun", "일", start = LocalDate.of(2027, 1, 3))
        val nextMonth = ScheduleItem("feb", "다음 달", start = LocalDate.of(2027, 2, 1))
        val all = listOf(nextMonth, sunday, saturday, ScheduleItem("undated", "날짜 없음"))
        assertEquals(listOf(saturday), itemsIn(ScheduleTab.THIS_WEEK, all, today))
        assertEquals(listOf(sunday, nextMonth), itemsAfterThisWeek(all, today))
        // 일요일에는 새로운 주가 시작된다.
        assertEquals(listOf(sunday), itemsIn(ScheduleTab.THIS_WEEK, all, sunday.start!!))
        assertEquals(listOf(nextMonth), itemsAfterThisWeek(all, sunday.start))
    }

    @Test
    fun `추가한 일정이 보이는 탭을 찾는다`() {
        fun tab(start: LocalDate?, end: LocalDate? = null) = ScheduleItem("a", "a", start = start, end = end).homeTab(today)
        assertEquals(ScheduleTab.NO_DATE, tab(null))
        assertEquals(ScheduleTab.OVERDUE, tab(today.minusDays(1)))
        assertEquals(ScheduleTab.THIS_WEEK, tab(today.minusDays(5), today))
        assertEquals(ScheduleTab.THIS_WEEK, tab(today.plusDays(30)))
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
