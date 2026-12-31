package io.github.soezlife7.schedulelist.notion

import io.github.soezlife7.schedulelist.schedule.Memo
import io.github.soezlife7.schedulelist.schedule.NewMemo
import io.github.soezlife7.schedulelist.schedule.NewSchedule
import io.github.soezlife7.schedulelist.schedule.ScheduleStatus
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** 실제 노션에 접속하지 않는다. 응답의 일정과 이름은 모두 지어낸 것이다. */
class NotionClientTest {
    private data class Sent(val method: String, val url: String, val headers: Map<String, String>, val body: String)

    private val sent = mutableListOf<Sent>()
    private val waits = mutableListOf<Long>()

    private fun client(vararg responses: HttpResponse): NotionClient {
        val queue = ArrayDeque(responses.toList())
        return NotionClient(
            token = "test-token",
            transport = { method, url, headers, body ->
                sent += Sent(method, url, headers, body.orEmpty())
                queue.removeFirst()
            },
            zone = ZoneId.of("Asia/Seoul"),
            sleep = { waits += it },
        )
    }

    private fun ok(body: String) = HttpResponse(200, body)

    private fun page(id: String, title: String, date: String = "null") = """
        {"object":"page","id":"$id","properties":{
          "할 일":{"type":"title","title":[{"plain_text":"$title"}]},
          "완료":{"type":"checkbox","checkbox":false},
          "상태":{"type":"status","status":{"name":"진행 중"}},
          "일정":{"type":"date","date":$date},
          "우선순위":{"type":"select","select":{"name":"높음"}},
          "단계":{"type":"select","select":{"name":"가짜 단계"}},
          "메모":{"type":"rich_text","rich_text":[{"plain_text":"가짜 "},{"plain_text":"메모"}]},
          "담당":{"type":"rich_text","rich_text":[{"plain_text":"김예시"}]},
          "사업":{"type":"formula","formula":{"type":"string","string":"가짜 사업"}}}}"""

    private fun list(vararg pages: String, next: String? = null) =
        ok("""{"object":"list","results":[${pages.joinToString()}],"has_more":${next != null},"next_cursor":${next?.let { "\"$it\"" }}}""")

    private fun assertJson(expected: String, actual: String) =
        assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement(actual))

    @Test
    fun `속성을 일정으로 읽는다`() {
        val item = client(list(page("p1", "예시 일정", """{"start":"2026-01-05","end":"2026-01-07"}""")))
            .openItems("ds").single()

        assertEquals("p1", item.id)
        assertEquals("예시 일정", item.title)
        assertEquals(LocalDate.of(2026, 1, 5), item.start)
        assertEquals(LocalDate.of(2026, 1, 7), item.end)
        assertEquals(ScheduleStatus.IN_PROGRESS, item.status)
        assertEquals("높음", item.priority)
        assertEquals("가짜 사업", item.project)
        assertEquals("가짜 단계", item.step)
        assertEquals("가짜 메모", item.memo)
        assertEquals("김예시", item.assignee)
    }

    @Test
    fun `날짜 없는 일정도 읽는다`() {
        val item = client(list(page("p1", "예시"))).openItems("ds").single()
        assertNull(item.start)
        assertNull(item.end)
    }

    @Test
    fun `시간이 있는 일정은 한국 날짜로 바꾼다`() {
        val item = client(list(page("p1", "예시", """{"start":"2026-01-05T20:00:00.000+00:00","end":null}""")))
            .openItems("ds").single()
        assertEquals(LocalDate.of(2026, 1, 6), item.start)
    }

    @Test
    fun `다음 쪽이 있으면 끝까지 읽는다`() {
        val items = client(list(page("p1", "하나"), next = "c2"), list(page("p2", "둘"))).openItems("ds")

        assertEquals(listOf("p1", "p2"), items.map { it.id })
        assertFalse(sent[0].body.contains("start_cursor"))
        assertTrue(sent[1].body.contains(""""start_cursor":"c2""""))
    }

    @Test
    fun `남은 일정만 요청하고 버전과 토큰을 보낸다`() {
        client(list()).openItems("ds")

        val request = sent.single()
        assertEquals("POST", request.method)
        assertEquals("https://api.notion.com/v1/data_sources/ds/query", request.url)
        assertEquals("Bearer test-token", request.headers["Authorization"])
        assertEquals("2026-03-11", request.headers["Notion-Version"])
        assertJson(
            """{"filter":{"and":[
                {"property":"완료","checkbox":{"equals":false}},
                {"property":"상태","status":{"does_not_equal":"완료"}}]},
                "sorts":[{"property":"일정","direction":"ascending"}],"page_size":100}""",
            request.body,
        )
    }

    @Test
    fun `체크하면 완료와 상태를 한 요청으로 바꾼다`() {
        client(ok("{}")).setStatus("p1", ScheduleStatus.DONE)

        assertEquals("PATCH", sent.single().method)
        assertEquals("https://api.notion.com/v1/pages/p1", sent.single().url)
        assertJson(
            """{"properties":{"완료":{"checkbox":true},"상태":{"status":{"name":"완료"}}}}""",
            sent.single().body,
        )
    }

    @Test
    fun `체크를 풀면 이전 상태로 되돌린다`() {
        client(ok("{}")).setStatus("p1", ScheduleStatus.WAITING)
        assertJson(
            """{"properties":{"완료":{"checkbox":false},"상태":{"status":{"name":"대기"}}}}""",
            sent.single().body,
        )
    }

    @Test
    fun `우선순위만 바꾸거나 비운다`() {
        val client = client(ok("{}"), ok("{}"))
        client.setPriority("p1", "낮음")
        client.setPriority("p1", null)
        assertJson("""{"properties":{"우선순위":{"select":{"name":"낮음"}}}}""", sent[0].body)
        assertJson("""{"properties":{"우선순위":{"select":null}}}""", sent[1].body)
    }

    @Test
    fun `새 일정을 추가한다`() {
        val day = LocalDate.of(2026, 1, 5)
        client(ok(page("new", "예시"))).add("ds", NewSchedule(" 예시 ", day, day.plusDays(2), "보통"))
        assertJson(
            """{"parent":{"type":"data_source_id","data_source_id":"ds"},"properties":{
                "할 일":{"title":[{"text":{"content":"예시"}}]},
                "완료":{"checkbox":false},"상태":{"status":{"name":"할 일"}},
                "일정":{"date":{"start":"2026-01-05","end":"2026-01-07"}},
                "우선순위":{"select":{"name":"보통"}}}}""",
            sent.single().body,
        )
    }

    @Test
    fun `날짜 없이 추가하면 일정 속성을 보내지 않는다`() {
        client(ok(page("new", "예시"))).add("ds", NewSchedule("예시"))
        assertFalse(sent.single().body.contains("\"일정\""))
    }

    @Test
    fun `필요한 속성을 갖춘 데이터베이스만 찾는다`() {
        val schedule = """{"id":"ds1","title":[{"plain_text":"예시 목록"}],"properties":{
            "할 일":{"type":"title"},"완료":{"type":"checkbox"},"상태":{"type":"status"},"일정":{"type":"date"}}}"""
        val other = """{"id":"ds2","title":[],"properties":{"이름":{"type":"title"}}}"""
        assertEquals(
            listOf(ScheduleSource("ds1", "예시 목록")),
            client(list(other, schedule)).findScheduleSources(),
        )
    }

    private fun memoPage(id: String, title: String) = """
        {"object":"page","id":"$id","created_time":"2026-01-05T20:00:00.000Z",
         "properties":{"완료":{"type":"checkbox","checkbox":true},"만든 시간":{"type":"created_time","created_time":"2026-01-05T20:00:00.000Z"},
         "이름":{"id":"title","type":"title","title":[{"plain_text":"$title"}]}}}"""

    @Test
    fun `이름이 메모인 데이터베이스만 메모로 쓴다`() {
        val other = """{"id":"ds1","title":[{"plain_text":"회의 메모"}],"properties":{}}"""
        val memo = """{"id":"ds2","title":[{"plain_text":"메모"}],"properties":{"이름":{"type":"title"}}}"""
        assertEquals("ds2", client(list(other, memo)).findMemoSource())
        assertNull(client(list(other)).findMemoSource())
    }

    @Test
    fun `메모를 최근 것부터 받는다`() {
        val memos = client(list(memoPage("m1", "예시 메모"))).memos("ds")
        assertEquals(
            listOf(Memo("m1", "예시 메모", LocalDate.of(2026, 1, 6), isDone = true)),
            memos,
        )
        assertJson(
            """{"sorts":[{"timestamp":"created_time","direction":"descending"}],"page_size":100}""",
            sent.single().body,
        )
    }

    @Test
    fun `메모 본문을 글로 바꾸고 못 보여주는 내용은 표시한다`() {
        fun block(type: String, text: String, more: String = "") =
            """{"id":"b-$text","type":"$type","has_children":false,"$type":{"rich_text":[{"plain_text":"$text"}]$more}}"""
        val body = client(
            list(
                block("paragraph", "첫 줄"),
                block("numbered_list_item", "하나"),
                block("numbered_list_item", "둘"),
                next = "c2",
            ),
            list(
                block("to_do", "할 것", ""","checked":false"""),
                block("to_do", "한 것", ""","checked":true"""),
                """{"id":"b-image","type":"image","has_children":false,"image":{}}""",
            ),
        ).memoBody("m1")

        assertEquals("첫 줄\n1. 하나\n2. 둘\n☐ 할 것\n☑ 한 것\n(노션에서 볼 수 있는 내용이 더 있습니다)", body)
        assertEquals("GET", sent[0].method)
        assertEquals("https://api.notion.com/v1/blocks/m1/children?page_size=100", sent[0].url)
        assertEquals("https://api.notion.com/v1/blocks/m1/children?page_size=100&start_cursor=c2", sent[1].url)
    }

    @Test
    fun `새 메모의 첫 줄은 제목이고 나머지는 본문이다`() {
        client(ok(memoPage("m1", "제목"))).addMemo("ds", NewMemo.from("\n 제목 \n본문 1\n\n본문 2\n")!!)
        assertJson(
            """{"parent":{"type":"data_source_id","data_source_id":"ds"},
                "properties":{"title":{"title":[{"text":{"content":"제목"}}]}},
                "children":[{"type":"paragraph","paragraph":{"rich_text":[{"text":{"content":"본문 1\n\n본문 2"}}]}}]}""",
            sent.single().body,
        )
        assertNull(NewMemo.from(" \n "))
    }

    private fun paragraph(id: String, text: String, more: String = "") =
        """{"id":"$id","type":"paragraph","paragraph":{"rich_text":[{"type":"text","plain_text":"$text"$more}]}}"""

    private fun memo(body: String) = Memo("m1", "제목", LocalDate.of(2026, 1, 6), body = body)

    @Test
    fun `메모를 고치면 바뀐 줄만 넣고 나서 옛 줄을 지운다`() {
        client(
            list(paragraph("b1", "가"), paragraph("b2", "나"), paragraph("b3", "다")),
            ok("{}"),
            ok("{}"),
            ok("{}"),
        ).updateMemo(memo("가\n나\n다"), NewMemo("새 제목", "가\n☐ 나나\n다"))

        assertEquals(
            listOf("GET blocks/m1/children?page_size=100", "PATCH pages/m1", "PATCH blocks/m1/children", "DELETE blocks/b2"),
            sent.map { "${it.method} ${it.url.removePrefix("https://api.notion.com/v1/")}" },
        )
        assertJson("""{"properties":{"title":{"title":[{"text":{"content":"새 제목"}}]}}}""", sent[1].body)
        assertJson(
            """{"position":{"type":"after_block","after_block":{"id":"b1"}},
                "children":[{"type":"to_do","to_do":{"rich_text":[{"text":{"content":"나나"}}],"checked":false}}]}""",
            sent[2].body,
        )
    }

    @Test
    fun `본문이 없던 메모에는 맨 앞에 넣는다`() {
        client(list(), ok("{}")).updateMemo(memo(""), NewMemo("제목", "새 줄"))
        assertTrue(sent.last().body.contains(""""position":{"type":"start"}"""))
    }

    @Test
    fun `제목만 고치면 본문을 건드리지 않는다`() {
        client(ok("{}")).updateMemo(memo("가"), NewMemo("새 제목", "가"))
        assertEquals("https://api.notion.com/v1/pages/m1", sent.single().url)
    }

    @Test
    fun `고치는 동안 노션에서 바뀌었으면 아무것도 바꾸지 않는다`() {
        assertThrows(NotionException::class.java) {
            client(list(paragraph("b1", "노션에서 고침"))).updateMemo(memo("가"), NewMemo("새 제목", "나"))
        }
        assertEquals("GET", sent.single().method)
    }

    @Test
    fun `되살릴 수 없는 내용이 지워지게 되면 저장하지 않는다`() {
        val image = """{"id":"b2","type":"image","image":{}}"""
        val marker = "(노션에서 볼 수 있는 내용이 더 있습니다)"
        assertThrows(NotionException::class.java) {
            client(list(paragraph("b1", "가"), image)).updateMemo(memo("가\n$marker"), NewMemo("제목", "가"))
        }
        val link = paragraph("b1", "여기", ""","href":"https://example.com"""")
        assertThrows(NotionException::class.java) {
            client(list(link)).updateMemo(memo("여기"), NewMemo("제목", "저기"))
        }
        assertTrue(sent.all { it.method == "GET" })

        // 그 줄을 남겨 두면 나머지는 고칠 수 있다.
        client(list(paragraph("b1", "가"), image), ok("{}"), ok("{}"))
            .updateMemo(memo("가\n$marker"), NewMemo("제목", "나\n$marker"))
        assertEquals("https://api.notion.com/v1/blocks/b1", sent.last().url)
    }

    @Test
    fun `메모를 완료하거나 휴지통으로 옮긴다`() {
        val client = client(ok("{}"), ok("{}"))
        client.setMemoDone("m1", true)
        client.trashMemo("m1")
        assertJson("""{"properties":{"완료":{"checkbox":true}}}""", sent[0].body)
        assertJson("""{"in_trash":true}""", sent[1].body)
    }

    @Test
    fun `긴 메모는 이모지를 자르지 않고 나눠 보낸다`() {
        val long = "가".repeat(1999) + "😀" + "나"
        client(ok(memoPage("m1", "제목"))).addMemo("ds", NewMemo("제목", long))
        assertTrue(sent.single().body.contains(""""${"가".repeat(1999)}""""))
        assertTrue(sent.single().body.contains(""""😀나""""))
    }

    @Test
    fun `요청이 많다는 응답은 기다렸다 다시 보낸다`() {
        client(HttpResponse(429, "", retryAfterSeconds = 3), ok("{}")).setStatus("p1", ScheduleStatus.DONE)
        assertEquals(2, sent.size)
        assertEquals(listOf(3000L), waits)
    }

    @Test
    fun `추가 요청은 서버 오류 때 다시 보내지 않아 중복을 막는다`() {
        val error = assertThrows(NotionException::class.java) {
            client(HttpResponse(502, "")).add("ds", NewSchedule("예시"))
        }
        assertEquals(NotionException.Kind.TEMPORARY, error.kind)
        assertEquals(1, sent.size)
    }

    @Test
    fun `오류를 구분하고 토큰을 메시지에 넣지 않는다`() {
        mapOf(
            401 to NotionException.Kind.UNAUTHORIZED,
            403 to NotionException.Kind.FORBIDDEN,
            404 to NotionException.Kind.NOT_FOUND,
            400 to NotionException.Kind.INVALID,
        ).forEach { (code, kind) ->
            val error = assertThrows(NotionException::class.java) {
                client(HttpResponse(code, """{"message":"test-token"}""")).setStatus("p1", ScheduleStatus.DONE)
            }
            assertEquals(kind, error.kind)
            assertFalse(error.message!!.contains("test-token"))
        }
    }
}
