package io.github.soezlife7.schedulelist.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.soezlife7.schedulelist.R
import io.github.soezlife7.schedulelist.notion.NotionException
import io.github.soezlife7.schedulelist.notion.ScheduleSource
import io.github.soezlife7.schedulelist.notion.SyncState
import io.github.soezlife7.schedulelist.schedule.Memo
import io.github.soezlife7.schedulelist.schedule.NewMemo
import io.github.soezlife7.schedulelist.schedule.NewSchedule
import io.github.soezlife7.schedulelist.schedule.SampleScheduleRepository
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleRepository
import io.github.soezlife7.schedulelist.schedule.ScheduleStatus
import io.github.soezlife7.schedulelist.scheduleApp
import io.github.soezlife7.schedulelist.settings.NotionConnection
import io.github.soezlife7.schedulelist.widget.SyncWorker
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application.scheduleApp
    private val sample = SampleScheduleRepository()

    /** 노션을 연결하기 전에는 예시 일정을 보여준다. */
    private val repository: ScheduleRepository
        get() = if (connection.value == null) sample else app.notion

    val connection: StateFlow<NotionConnection?> = app.connections.connection

    val syncState: StateFlow<SyncState> = app.notion.state

    val items: StateFlow<List<ScheduleItem>> = connection
        .flatMapLatest { if (it == null) sample.items else app.notion.items }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val memos: StateFlow<List<Memo>> = connection
        .flatMapLatest { if (it == null) sample.memos else app.notion.memos }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * 토큰은 화면이 접히거나 펼쳐져도 남아야 해서 여기에 둔다.
     * rememberSaveable은 화면 상태와 함께 시스템에 저장되므로 토큰에 쓰지 않는다.
     */
    var tokenInput by mutableStateOf("")
    var sources by mutableStateOf<List<ScheduleSource>>(emptyList())
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    fun setDone(id: String, done: Boolean) {
        viewModelScope.launch { repository.setDone(id, done) }
    }

    fun setStatus(id: String, status: ScheduleStatus) {
        viewModelScope.launch { repository.setStatus(id, status) }
    }

    fun setPriority(id: String, priority: String?) {
        viewModelScope.launch { repository.setPriority(id, priority) }
    }

    fun refresh() {
        if (connection.value != null) SyncWorker.syncNow(app)
    }

    fun add(new: NewSchedule, onSaved: (ScheduleItem) -> Unit) = run(offline = R.string.add_unknown) {
        onSaved(repository.add(new))
    }

    fun addMemo(new: NewMemo, onSaved: (Memo) -> Unit) = run(offline = R.string.add_unknown) {
        onSaved(repository.addMemo(new))
    }

    fun setMemoDone(id: String, done: Boolean) {
        viewModelScope.launch { repository.setMemoDone(id, done) }
    }

    fun updateMemo(old: Memo, new: NewMemo, onSaved: () -> Unit) = run(offline = R.string.edit_unknown) {
        repository.updateMemo(old, new)
        onSaved()
    }

    fun deleteMemo(id: String, onDeleted: () -> Unit) = run(offline = R.string.connect_offline) {
        repository.deleteMemo(id)
        onDeleted()
    }

    /** 본문을 받지 못했으면 그 이유를 돌려준다. */
    suspend fun loadMemo(id: String): String? = try {
        repository.loadMemo(id)
        null
    } catch (e: NotionException) {
        e.message
    } catch (_: IOException) {
        app.getString(R.string.connect_offline)
    }

    fun findSources(onConnected: () -> Unit) = run(offline = R.string.connect_offline) {
        val token = tokenInput.trim()
        val found = app.notion.findSources(token)
        when (found.size) {
            0 -> message = app.getString(R.string.connect_none)
            1 -> finishConnecting(token, found.single(), onConnected)
            else -> sources = found
        }
    }

    fun choose(source: ScheduleSource, onConnected: () -> Unit) = run(offline = R.string.connect_offline) {
        finishConnecting(tokenInput.trim(), source, onConnected)
    }

    fun disconnect() = run(offline = R.string.connect_offline) { app.notion.disconnect() }

    fun clearForm() {
        tokenInput = ""
        sources = emptyList()
        message = null
    }

    private suspend fun finishConnecting(token: String, source: ScheduleSource, onConnected: () -> Unit) {
        app.notion.connect(token, source)
        SyncWorker.syncPeriodically(app)
        clearForm()
        onConnected()
    }

    /** 두 번 눌러도 한 번만 실행한다. */
    private fun run(@StringRes offline: Int, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: NotionException) {
                message = e.message
            } catch (_: IOException) {
                message = app.getString(offline)
            } finally {
                busy = false
            }
        }
    }
}
