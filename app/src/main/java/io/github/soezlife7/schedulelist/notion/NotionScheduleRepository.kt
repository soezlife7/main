package io.github.soezlife7.schedulelist.notion

import io.github.soezlife7.schedulelist.schedule.Memo
import io.github.soezlife7.schedulelist.schedule.NewMemo
import io.github.soezlife7.schedulelist.schedule.NewSchedule
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleRepository
import io.github.soezlife7.schedulelist.schedule.ScheduleStatus
import io.github.soezlife7.schedulelist.settings.ConnectionStore
import io.github.soezlife7.schedulelist.settings.NotionConnection
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class SyncResult { DONE, RETRY_LATER, FAILED }

/**
 * 노션 일정을 휴대폰에 저장해 두고 앱과 위젯에 함께 보여준다.
 * 변경은 휴대폰에 먼저 반영하고 [sync]에서 노션에 보낸다. 그래서 인터넷이 끊겨 있어도 바꿀 수 있다.
 */
class NotionScheduleRepository(
    private val connections: ConnectionStore,
    private val file: SyncStateFile,
    private val transport: HttpTransport,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val io: CoroutineDispatcher = Dispatchers.IO,
    /** 상태가 바뀔 때마다 부른다. 위젯을 다시 그리고 전송을 예약하는 데 쓴다. */
    private val onLocalChange: suspend () -> Unit = {},
) : ScheduleRepository {
    private val stateLock = Mutex()
    private val syncLock = Mutex()
    private val mutableState = MutableStateFlow(file.read())

    val state: StateFlow<SyncState> = mutableState

    override val items: Flow<List<ScheduleItem>> = state.map { it.visibleItems }

    override val memos: Flow<List<Memo>> = state.map { it.visibleMemos }

    /** 토큰을 확인하고 일정 데이터베이스 후보를 돌려준다. 아직 저장하지 않는다. */
    suspend fun findSources(token: String): List<ScheduleSource> =
        withContext(io) { client(token).findScheduleSources() }

    suspend fun connect(token: String, source: ScheduleSource) {
        syncLock.withLock {
            // 다른 데이터베이스의 일정이나 보내지 못한 변경이 섞이지 않게 비운다.
            update { SyncState() }
            withContext(io) { connections.save(NotionConnection(token, source.id, source.title)) }
        }
        onLocalChange()
    }

    suspend fun disconnect() {
        syncLock.withLock {
            withContext(io) {
                connections.clear()
                stateLock.withLock {
                    file.delete()
                    mutableState.value = SyncState()
                }
            }
        }
        onLocalChange()
    }

    override suspend fun setDone(id: String, done: Boolean) = changeStatus(id) { state, item ->
        when {
            item.isDone == done -> item.status
            done -> ScheduleStatus.DONE
            else -> state.completed[id]?.previous ?: ScheduleStatus.TODO
        }
    }

    override suspend fun setStatus(id: String, status: ScheduleStatus) = changeStatus(id) { _, _ -> status }

    private suspend fun changeStatus(id: String, next: (SyncState, ScheduleItem) -> ScheduleStatus) {
        update { state ->
            val item = state.visibleItems.find { it.id == id } ?: return@update state
            val status = next(state, item)
            if (item.status == status) return@update state
            state.copy(
                pending = state.pending + (id to status),
                completed = if (status == ScheduleStatus.DONE) {
                    state.completed + (id to Completed(item.status, today()))
                } else {
                    state.completed - id
                },
                error = null,
            )
        }
        onLocalChange()
    }

    override suspend fun setPriority(id: String, priority: String?) {
        update { state ->
            val item = state.visibleItems.find { it.id == id } ?: return@update state
            if (item.priority == priority) return@update state
            state.copy(pendingPriority = state.pendingPriority + (id to priority), error = null)
        }
        onLocalChange()
    }

    /** 추가는 두 번 보내면 중복되므로 예약하지 않고 바로 보낸 결과를 알려준다. */
    override suspend fun add(new: NewSchedule): ScheduleItem {
        val connection = requireConnection()
        val item = withContext(io) { client(connection.token).add(connection.sourceId, new) }
        update { state -> state.copy(items = state.items.filter { it.id != item.id } + item) }
        onLocalChange()
        return item
    }

    /** 본문만 받는다. 목록은 바뀌지 않으므로 위젯을 다시 그리거나 전송을 예약하지 않는다. */
    override suspend fun loadMemo(id: String) {
        val token = requireConnection().token
        val body = withContext(io) { client(token).memoBody(id) }
        update { state -> state.copy(memos = state.memos.map { if (it.id == id) it.copy(body = body) else it }) }
    }

    override suspend fun addMemo(new: NewMemo): Memo {
        val connection = requireConnection()
        val sourceId = state.value.memoSourceId
            ?: throw NotionException(NotionException.Kind.NOT_FOUND, "노션의 메모를 찾지 못했습니다. 메모를 연결에 추가했는지 확인해 주세요.")
        val memo = withContext(io) { client(connection.token).addMemo(sourceId, new) }
        update { state -> state.copy(memos = listOf(memo) + state.memos.filter { it.id != memo.id }) }
        onLocalChange()
        return memo
    }

    override suspend fun setMemoDone(id: String, done: Boolean) {
        update { state -> state.copy(pendingMemoDone = state.pendingMemoDone + (id to done), error = null) }
        onLocalChange()
    }

    override suspend fun updateMemo(old: Memo, new: NewMemo) {
        val token = requireConnection().token
        withContext(io) { client(token).updateMemo(old, new) }
        update { state ->
            state.copy(
                memos = state.memos.map { if (it.id == old.id) it.copy(title = new.title, body = new.body) else it },
            )
        }
        onLocalChange()
    }

    override suspend fun deleteMemo(id: String) {
        val token = requireConnection().token
        withContext(io) { client(token).trashMemo(id) }
        update { state ->
            state.copy(memos = state.memos.filter { it.id != id }, pendingMemoDone = state.pendingMemoDone - id)
        }
        onLocalChange()
    }

    private fun requireConnection(): NotionConnection = connections.connection.value
        ?: throw NotionException(NotionException.Kind.UNAUTHORIZED, "노션이 연결되지 않았습니다.")

    /** 밀린 변경을 보낸 다음 노션의 최신 일정을 받아온다. */
    suspend fun sync(): SyncResult = syncLock.withLock {
        val connection = connections.connection.value ?: return SyncResult.DONE
        val client = client(connection.token)
        try {
            val rejected = pushPending(client)
            val fetched = withContext(io) { client.openItems(connection.sourceId) }
            update { state ->
                val completed = state.completed.filterValues { it.on == today() }
                val ids = fetched.map { it.id }.toSet()
                // 오늘 완료했거나 받아오는 동안 다시 누른 일정은 노션 응답에 없어도 남겨 둔다.
                val kept = state.items.filter { it.id !in ids && (it.id in completed || it.id in state.unsentIds) }
                state.copy(
                    items = fetched + kept,
                    completed = completed,
                    syncedAt = clock.millis(),
                    error = rejected,
                )
            }
            // 메모를 받지 못해도 일정은 이미 새로 받은 상태로 남는다.
            syncMemos(client)
            if (rejected == null) SyncResult.DONE else SyncResult.FAILED
        } catch (e: NotionException) {
            update { it.copy(error = e.message) }
            if (e.retryable) SyncResult.RETRY_LATER else SyncResult.FAILED
        } catch (_: IOException) {
            update { it.copy(error = OFFLINE) }
            SyncResult.RETRY_LATER
        }
    }

    private suspend fun syncMemos(client: NotionClient) {
        val (sourceId, fetched) = withContext(io) { fetchMemos(client, state.value.memoSourceId) }
        update { state ->
            val bodies = state.memos.associate { it.id to it.body }
            state.copy(memoSourceId = sourceId, memos = fetched.map { it.copy(body = bodies[it.id]) })
        }
    }

    /** 알던 데이터베이스가 없어졌거나 공유가 풀렸으면 다시 찾는다. */
    private fun fetchMemos(client: NotionClient, knownId: String?): Pair<String?, List<Memo>> {
        if (knownId != null) {
            try {
                return knownId to client.memos(knownId)
            } catch (e: NotionException) {
                if (e.kind != NotionException.Kind.NOT_FOUND) throw e
            }
        }
        val foundId = client.findMemoSource() ?: return null to emptyList()
        return foundId to client.memos(foundId)
    }

    /** 밀린 상태, 우선순위, 메모 완료를 보낸다. 노션이 거절한 변경이 있으면 그 이유를 돌려준다. */
    private suspend fun pushPending(client: NotionClient): String? {
        var rejected: String? = null
        for ((id, status) in state.value.pending) {
            push(
                send = { client.setStatus(id, status) },
                sent = { state ->
                    state.copy(
                        items = state.items.map { if (it.id == id) it.copy(status = status) else it },
                        pending = state.pending.withoutSent(id, status),
                    )
                },
                undone = { state ->
                    state.copy(pending = state.pending.withoutSent(id, status), completed = state.completed - id)
                },
            )?.let { rejected = it }
        }
        for ((id, priority) in state.value.pendingPriority) {
            push(
                send = { client.setPriority(id, priority) },
                sent = { state ->
                    state.copy(
                        items = state.items.map { if (it.id == id) it.copy(priority = priority) else it },
                        pendingPriority = state.pendingPriority.withoutSent(id, priority),
                    )
                },
                undone = { state -> state.copy(pendingPriority = state.pendingPriority.withoutSent(id, priority)) },
            )?.let { rejected = it }
        }
        for ((id, done) in state.value.pendingMemoDone) {
            push(
                send = { client.setMemoDone(id, done) },
                sent = { state ->
                    state.copy(
                        memos = state.memos.map { if (it.id == id) it.copy(isDone = done) else it },
                        pendingMemoDone = state.pendingMemoDone.withoutSent(id, done),
                    )
                },
                undone = { state -> state.copy(pendingMemoDone = state.pendingMemoDone.withoutSent(id, done)) },
            )?.let { rejected = it }
        }
        return rejected
    }

    /** 노션이 거절한 변경은 버리고 화면을 노션 상태로 되돌린다. 그 이유를 돌려준다. */
    private suspend fun push(
        send: () -> Unit,
        sent: (SyncState) -> SyncState,
        undone: (SyncState) -> SyncState,
    ): String? = try {
        withContext(io) { send() }
        update(sent)
        null
    } catch (e: NotionException) {
        // 토큰 문제나 일시적인 오류면 변경을 버리지 않는다. 고친 뒤 다시 보낼 수 있다.
        if (e.retryable || e.kind == NotionException.Kind.UNAUTHORIZED) throw e
        update(undone)
        "변경을 노션에 저장하지 못해 되돌렸습니다. ${e.message}"
    }

    /** 보내는 동안 사용자가 다시 바꿨다면 새 변경은 남겨 둔다. */
    private fun <T> Map<String, T>.withoutSent(id: String, sent: T) = if (this[id] == sent) this - id else this

    private suspend fun update(change: (SyncState) -> SyncState) = stateLock.withLock {
        val next = change(mutableState.value)
        if (next != mutableState.value) {
            withContext(io) { file.write(next) }
            mutableState.value = next
        }
    }

    private fun client(token: String) = NotionClient(token, transport, clock.zone)

    private fun today(): LocalDate = LocalDate.now(clock)

    companion object {
        const val OFFLINE = "인터넷에 연결되지 않아 마지막으로 받은 내용을 보여줍니다."
    }
}
