package io.github.soezlife7.schedulelist.notion

import io.github.soezlife7.schedulelist.schedule.NewMemo
import io.github.soezlife7.schedulelist.schedule.NewSchedule
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleStatus
import io.github.soezlife7.schedulelist.settings.ConnectionStore
import io.github.soezlife7.schedulelist.settings.NotionConnection
import java.io.File
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class NotionScheduleRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private class FakeConnections(connected: Boolean) : ConnectionStore {
        override val connection =
            MutableStateFlow(if (connected) NotionConnection("test-token", "ds", "예시") else null)

        override fun save(connection: NotionConnection) {
            this.connection.value = connection
        }

        override fun clear() {
            connection.value = null
        }
    }

    /** 노션 흉내: 상태를 기억하고 완료되지 않은 것만 돌려준다. */
    private class FakeNotion : HttpTransport {
        val statuses = linkedMapOf("a" to "대기", "b" to "할 일")
        val checked = mutableSetOf<String>()
        val priorities = mutableMapOf<String, String>()
        var patches = 0
        var offline = false
        var patchCode = 200
        var duringPatch: () -> Unit = {}
        var memoSource: String? = null
        val memos = mutableListOf("m1")
        val doneMemos = mutableSetOf<String>()

        override fun send(method: String, url: String, headers: Map<String, String>, body: String?): HttpResponse {
            if (offline) throw IOException("offline")
            return when {
                "/pages/m" in url -> {
                    val id = url.substringAfterLast('/')
                    if ("in_trash" in body!!) memos -= id
                    if ("\"checkbox\":true" in body) doneMemos += id
                    if ("\"checkbox\":false" in body) doneMemos -= id
                    HttpResponse(200, "{}")
                }
                method == "PATCH" -> {
                    patches++
                    if (patchCode == 200) {
                        val id = url.substringAfterLast('/')
                        Regex(""""select":\{"name":"([^"]+)"""").find(body!!)?.let { priorities[id] = it.groupValues[1] }
                        Regex(""""status":\{"name":"([^"]+)"""").find(body)?.let {
                            statuses[id] = it.groupValues[1]
                            if ("\"checkbox\":true" in body) checked += id else checked -= id
                        }
                    }
                    duringPatch()
                    HttpResponse(patchCode, "{}")
                }
                url.endsWith("/search") -> HttpResponse(
                    200,
                    """{"results":[${memoSource?.let { """{"id":"$it","title":[{"plain_text":"메모"}]}""" }.orEmpty()}]}""",
                )
                "/blocks/" in url -> HttpResponse(
                    200,
                    """{"results":[{"id":"b1","type":"paragraph","paragraph":{"rich_text":[{"plain_text":"본문"}]}}]}""",
                )
                "/data_sources/memo" in url ->
                    if (memoSource != null && memoSource!! in url) {
                        HttpResponse(200, """{"results":[${memos.joinToString { memo(it) }}]}""")
                    } else {
                        HttpResponse(404, "{}")
                    }
                url.endsWith("/pages") && memoSource != null && memoSource!! in body!! -> {
                    memos.add(0, "m-new")
                    HttpResponse(200, memo("m-new"))
                }
                url.endsWith("/pages") -> {
                    statuses["new"] = "할 일"
                    HttpResponse(200, page("new"))
                }
                else -> {
                    val open = statuses.keys.filter { statuses[it] != "완료" && it !in checked }
                    HttpResponse(200, """{"results":[${open.joinToString { page(it) }}],"has_more":false}""")
                }
            }
        }

        private fun memo(id: String) = """{"id":"$id","created_time":"2026-12-29T03:00:00.000Z","properties":{
            "완료":{"checkbox":${id in doneMemos}},"이름":{"title":[{"plain_text":"예시 $id"}]}}}"""

        private fun page(id: String) = """{"id":"$id","properties":{
            "할 일":{"title":[{"plain_text":"예시 $id"}]},
            "상태":{"status":{"name":"${statuses[id]}"}},
            "우선순위":{"select":${priorities[id]?.let { """{"name":"$it"}""" }}},
            "완료":{"checkbox":${id in checked}}}}"""
    }

    private val notion = FakeNotion()
    private var now = Instant.parse("2026-12-30T03:00:00Z")
    private val clock = object : Clock() {
        override fun getZone() = ZoneId.of("Asia/Seoul")
        override fun withZone(zone: ZoneId?) = this
        override fun instant() = now
    }

    private fun repository(connected: Boolean = true) = NotionScheduleRepository(
        FakeConnections(connected),
        SyncStateFile(File(folder.root, "state.json")),
        notion,
        clock,
    )

    private fun NotionScheduleRepository.visible(): Map<String, ScheduleStatus> =
        state.value.visibleItems.associate { it.id to it.status }

    @Test
    fun `체크는 바로 보이고 동기화하면 완료와 상태가 함께 바뀐다`() = runTest {
        val repository = repository()
        repository.sync()
        repository.setDone("a", true)
        assertEquals(ScheduleStatus.DONE, repository.visible()["a"])
        assertEquals("대기", notion.statuses["a"])

        assertEquals(SyncResult.DONE, repository.sync())
        assertEquals("완료", notion.statuses["a"])
        assertTrue("a" in notion.checked)
        assertTrue(repository.state.value.pending.isEmpty())
    }

    @Test
    fun `완료한 날에는 체크를 풀어 이전 상태로 되돌릴 수 있다`() = runTest {
        val repository = repository()
        repository.sync()
        repository.setDone("a", true)
        repository.sync()
        assertEquals(ScheduleStatus.DONE, repository.visible()["a"])

        repository.setDone("a", false)
        repository.sync()
        assertEquals("대기", notion.statuses["a"])
        assertFalse("a" in notion.checked)
        assertEquals(ScheduleStatus.WAITING, repository.visible()["a"])
    }

    @Test
    fun `다음 날에는 완료한 일정이 목록에서 사라진다`() = runTest {
        val repository = repository()
        repository.sync()
        repository.setDone("a", true)
        repository.sync()
        now = now.plusSeconds(86_400)
        repository.sync()
        assertEquals(setOf("b"), repository.visible().keys)
    }

    @Test
    fun `인터넷이 끊겨도 체크가 남고 앱을 다시 켜도 나중에 보낸다`() = runTest {
        val first = repository()
        first.sync()
        notion.offline = true
        first.setDone("a", true)
        assertEquals(SyncResult.RETRY_LATER, first.sync())
        assertEquals(NotionScheduleRepository.OFFLINE, first.state.value.error)

        val reopened = repository()
        assertEquals(ScheduleStatus.DONE, reopened.visible()["a"])
        notion.offline = false
        assertEquals(SyncResult.DONE, reopened.sync())
        assertEquals("완료", notion.statuses["a"])
        assertNull(reopened.state.value.error)
    }

    @Test
    fun `노션이 거절하면 체크를 되돌리고 이유를 보여준다`() = runTest {
        val repository = repository()
        repository.sync()
        notion.patchCode = 403
        repository.setDone("a", true)
        assertEquals(SyncResult.FAILED, repository.sync())
        assertEquals(ScheduleStatus.WAITING, repository.visible()["a"])
        assertTrue(repository.state.value.error!!.contains("되돌렸습니다"))
    }

    @Test
    fun `토큰이 취소되면 체크를 버리지 않는다`() = runTest {
        val repository = repository()
        repository.sync()
        notion.patchCode = 401
        repository.setDone("a", true)
        assertEquals(SyncResult.FAILED, repository.sync())
        assertEquals(mapOf("a" to ScheduleStatus.DONE), repository.state.value.pending)
    }

    @Test
    fun `보내는 동안 다시 누르면 마지막 선택이 남는다`() = runTest {
        val repository = repository()
        repository.sync()
        repository.setDone("a", true)
        notion.duringPatch = {
            notion.duringPatch = {}
            kotlinx.coroutines.runBlocking { repository.setDone("a", false) }
        }
        repository.sync()
        assertEquals(ScheduleStatus.WAITING, repository.visible()["a"])
        repository.sync()
        assertEquals("대기", notion.statuses["a"])
        assertEquals(2, notion.patches)
    }

    @Test
    fun `상태와 우선순위를 바꾸면 바로 보이고 끊겨도 나중에 보낸다`() = runTest {
        val first = repository()
        first.sync()
        notion.offline = true
        first.setStatus("b", ScheduleStatus.IN_PROGRESS)
        first.setPriority("b", "높음")
        assertEquals(SyncResult.RETRY_LATER, first.sync())
        assertEquals(ScheduleStatus.IN_PROGRESS, first.visible()["b"])

        val reopened = repository()
        assertEquals("높음", reopened.state.value.visibleItems.single { it.id == "b" }.priority)
        notion.offline = false
        assertEquals(SyncResult.DONE, reopened.sync())
        assertEquals("진행 중", notion.statuses["b"])
        assertEquals("높음", notion.priorities["b"])
        assertTrue(reopened.state.value.unsentIds.isEmpty())
        assertEquals("높음", reopened.state.value.visibleItems.single { it.id == "b" }.priority)
    }

    @Test
    fun `노션이 우선순위를 거절하면 되돌린다`() = runTest {
        val repository = repository()
        repository.sync()
        notion.patchCode = 403
        repository.setPriority("a", "낮음")
        assertEquals(SyncResult.FAILED, repository.sync())
        assertNull(repository.state.value.visibleItems.single { it.id == "a" }.priority)
        assertTrue(repository.state.value.error!!.contains("되돌렸습니다"))
    }

    @Test
    fun `이전 버전이 저장한 파일도 읽는다`() {
        val file = File(folder.root, "old.json")
        file.writeText("""{"items":[{"id":"x","title":"예시"}],"pending":{"x":"DONE"},"syncedAt":1,"unknown":1}""")
        assertEquals(ScheduleStatus.DONE, SyncStateFile(file).read().visibleItems.single().status)
    }

    @Test
    fun `추가한 일정이 바로 보인다`() = runTest {
        val repository = repository()
        repository.sync()
        repository.add(NewSchedule("예시 new"))
        assertEquals(ScheduleItem("new", "예시 new"), repository.state.value.visibleItems.last())
    }

    @Test
    fun `메모를 공유하지 않아도 일정은 받고 공유하면 다음에 찾는다`() = runTest {
        val repository = repository()
        assertEquals(SyncResult.DONE, repository.sync())
        assertEquals(setOf("a", "b"), repository.visible().keys)
        assertNull(repository.state.value.memoSourceId)

        notion.memoSource = "memo1"
        repository.sync()
        assertEquals(listOf("예시 m1"), repository.state.value.memos.map { it.title })

        // 데이터베이스를 새로 만들어 공유하면 다시 찾는다.
        notion.memoSource = "memo2"
        repository.sync()
        assertEquals("memo2", repository.state.value.memoSourceId)
    }

    @Test
    fun `받아 둔 메모 본문은 다시 맞춘 뒤에도 남는다`() = runTest {
        notion.memoSource = "memo1"
        val repository = repository()
        repository.sync()
        repository.loadMemo("m1")
        repository.sync()
        assertEquals("본문", repository.state.value.memos.single().body)
        assertEquals("본문", repository().state.value.memos.single().body)
    }

    @Test
    fun `추가한 메모가 맨 위에 바로 보인다`() = runTest {
        notion.memoSource = "memo1"
        val repository = repository()
        repository.sync()
        repository.addMemo(NewMemo("새 제목", "새 본문"))
        assertEquals(listOf("m-new", "m1"), repository.state.value.memos.map { it.id })
        assertEquals("새 본문", repository.state.value.memos.first().body)
    }

    @Test
    fun `메모를 체크하면 바로 보이고 끊겨도 나중에 보낸다`() = runTest {
        notion.memoSource = "memo1"
        val first = repository()
        first.sync()
        notion.offline = true
        first.setMemoDone("m1", true)
        assertEquals(SyncResult.RETRY_LATER, first.sync())

        val reopened = repository()
        assertTrue(reopened.state.value.visibleMemos.single().isDone)
        notion.offline = false
        assertEquals(SyncResult.DONE, reopened.sync())
        assertEquals(setOf("m1"), notion.doneMemos)
        assertTrue(reopened.state.value.unsentIds.isEmpty())
        assertTrue(reopened.state.value.memos.single().isDone)
    }

    @Test
    fun `메모를 고치고 지우면 목록에 바로 반영된다`() = runTest {
        notion.memoSource = "memo1"
        val repository = repository()
        repository.sync()
        repository.loadMemo("m1")
        repository.updateMemo(repository.state.value.memos.single(), NewMemo("고친 제목", "본문"))
        assertEquals("고친 제목", repository.state.value.memos.single().title)

        repository.deleteMemo("m1")
        assertTrue(repository.state.value.memos.isEmpty())
        assertTrue(notion.memos.isEmpty())
    }

    @Test
    fun `연결을 끊으면 휴대폰에 저장한 일정도 지운다`() = runTest {
        val repository = repository()
        repository.sync()
        repository.disconnect()
        assertTrue(repository.state.value.items.isEmpty())
        assertFalse(File(folder.root, "state.json").exists())
        assertTrue(repository(connected = false).state.value.items.isEmpty())
    }

    @Test
    fun `날짜 있는 일정도 저장했다가 그대로 읽는다`() {
        val file = SyncStateFile(File(folder.root, "round.json"))
        val day = LocalDate.of(2026, 1, 5)
        val state = SyncState(
            items = listOf(ScheduleItem("x", "예시", ScheduleStatus.TODO, day, day.plusDays(1), "높음", "메모", "가짜")),
            completed = mapOf("y" to Completed(ScheduleStatus.WAITING, day)),
        )
        file.write(state)
        assertEquals(state, file.read())
    }
}
