package io.github.soezlife7.schedulelist.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.soezlife7.schedulelist.R
import io.github.soezlife7.schedulelist.notion.SyncState
import io.github.soezlife7.schedulelist.schedule.Memo
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleTab
import io.github.soezlife7.schedulelist.schedule.fullText
import io.github.soezlife7.schedulelist.schedule.homeTab
import io.github.soezlife7.schedulelist.schedule.itemsAfterThisWeek
import io.github.soezlife7.schedulelist.schedule.itemsIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** 이 너비부터 목록과 상세를 나란히 보여준다. 폴드7의 접은 화면은 이보다 좁고 펼친 화면은 넓다. */
private val TwoPaneMinWidth = 600.dp

/** 시안의 펼친 화면에서 목록이 차지하는 너비 */
private val ListPaneMaxWidth = 371.dp

private val MemoSaver = Saver<Memo?, String>(
    save = { memo -> memo?.let { Json.encodeToString(it) } },
    restore = { Json.decodeFromString<Memo>(it) },
)

/** 위젯에서 앱을 열며 바로 보여 달라고 한 화면 */
sealed interface OpenRequest {
    data object AddSchedule : OpenRequest
    data object AddMemo : OpenRequest
    data class ShowMemo(val id: String) : OpenRequest
}

private enum class AddForm { SCHEDULE, MEMO, EDIT_MEMO }

@Composable
fun ScheduleApp(
    request: OpenRequest? = null,
    onRequestHandled: () -> Unit = {},
    viewModel: ScheduleViewModel = viewModel(),
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val memos by viewModel.memos.collectAsStateWithLifecycle()
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val sync by viewModel.syncState.collectAsStateWithLifecycle()
    val resources = LocalResources.current

    // 날짜와 "몇 분 전"이 화면을 켜 둔 동안에도 맞게 바뀐다.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    LifecycleResumeEffect(Unit) {
        now = System.currentTimeMillis()
        viewModel.refresh()
        onPauseOrDispose {}
    }
    val today = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()

    // 접거나 펼쳐도 고른 일정과 입력하던 내용이 유지된다.
    var tab by rememberSaveable { mutableStateOf(ScheduleTab.THIS_WEEK) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedMemoId by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf<AddForm?>(null) }
    var connecting by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf(emptyDraft(today)) }
    var memoDraft by rememberSaveable { mutableStateOf("") }
    /** 고치기 시작할 때의 메모. 그사이 노션에서 바뀌었는지 비교한다. */
    var editedMemo by rememberSaveable(stateSaver = MemoSaver) { mutableStateOf<Memo?>(null) }

    val toasts = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun toast(text: Int, undo: (() -> Unit)? = null) {
        scope.launch {
            toasts.currentSnackbarData?.dismiss()
            val result = toasts.showSnackbar(
                message = resources.getString(text),
                actionLabel = undo?.let { resources.getString(R.string.undo) },
                duration = if (undo == null) SnackbarDuration.Short else SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) undo?.invoke()
        }
    }
    val setDone = { item: ScheduleItem, done: Boolean ->
        viewModel.setDone(item.id, done)
        toast(if (done) R.string.toast_done else R.string.toast_undone) { viewModel.setStatus(item.id, item.status) }
    }
    val setMemoDone = { memo: Memo, done: Boolean ->
        viewModel.setMemoDone(memo.id, done)
        toast(if (done) R.string.toast_done else R.string.toast_undone) { viewModel.setMemoDone(memo.id, !done) }
    }
    val startAdding = { form: AddForm ->
        viewModel.clearForm()
        draft = emptyDraft(today)
        memoDraft = ""
        connecting = false
        adding = form
    }
    val closeForm = {
        viewModel.clearForm()
        adding = null
        connecting = false
    }

    LaunchedEffect(request) {
        when (request) {
            null -> return@LaunchedEffect
            OpenRequest.AddSchedule -> startAdding(AddForm.SCHEDULE)
            OpenRequest.AddMemo -> startAdding(AddForm.MEMO)
            is OpenRequest.ShowMemo -> {
                closeForm()
                tab = ScheduleTab.MEMO
                selectedMemoId = request.id
            }
        }
        onRequestHandled()
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(palette.background).safeDrawingPadding()) {
        val twoPane = maxWidth >= TwoPaneMinWidth
        val listWidth = if (twoPane) (maxWidth * 0.47f).coerceAtMost(ListPaneMaxWidth) else maxWidth
        val openItems = items.filter { !it.isDone }
        val inMemos = tab == ScheduleTab.MEMO
        val chosen = items.find { it.id == selectedId }.takeUnless { inMemos }
        val chosenMemo = memos.find { it.id == selectedMemoId }.takeIf { inMemos }
        // 펼친 화면의 오른쪽이 비지 않도록, 고른 것이 없으면 오늘 일정이나 목록의 첫 줄을 보여준다.
        val shown = chosen ?: if (twoPane) firstToShow(openItems, tab, today) else null
        val shownMemo = chosenMemo ?: (memos.find { !it.isDone } ?: memos.firstOrNull()).takeIf { twoPane && inMemos }
        val closeDetail = {
            selectedId = null
            selectedMemoId = null
        }

        BackHandler(enabled = !twoPane && (chosen != null || chosenMemo != null)) { closeDetail() }
        BackHandler(enabled = adding != null || connecting) { closeForm() }

        val list: @Composable (Modifier) -> Unit = { modifier ->
            ListPane(
                openItems = openItems,
                memos = memos,
                memosShared = connection == null || sync.memoSourceId != null,
                today = today,
                notice = if (connection == null) {
                    Notice(stringResource(R.string.sample_notice), isError = false)
                } else {
                    syncNotice(sync, now)
                },
                tab = tab,
                onTabChange = { tab = it },
                highlightedId = (shown?.id ?: shownMemo?.id).takeIf { twoPane && adding == null },
                onSelect = {
                    closeForm()
                    selectedId = it.id
                },
                onSelectMemo = {
                    closeForm()
                    selectedMemoId = it.id
                },
                onMemoDoneChange = setMemoDone,
                onDoneChange = setDone,
                onRefresh = if (connection == null) null else viewModel::refresh,
                onConnect = { connecting = true },
                onAdd = { startAdding(if (inMemos) AddForm.MEMO else AddForm.SCHEDULE) },
                modifier = modifier,
            )
        }
        val addMemo: @Composable (Modifier) -> Unit = { modifier ->
            MemoFormPane(
                title = stringResource(R.string.add_memo),
                text = memoDraft,
                onTextChange = { memoDraft = it },
                busy = viewModel.busy,
                message = viewModel.message,
                onSave = { new ->
                    viewModel.addMemo(new) { saved ->
                        closeForm()
                        tab = ScheduleTab.MEMO
                        selectedMemoId = saved.id.takeIf { twoPane }
                        toast(R.string.toast_memo_added)
                    }
                },
                modifier = modifier,
            )
        }
        val editMemo: @Composable (Modifier) -> Unit = { modifier ->
            MemoFormPane(
                title = stringResource(R.string.edit_memo),
                text = memoDraft,
                onTextChange = { memoDraft = it },
                busy = viewModel.busy,
                message = viewModel.message,
                onSave = { new ->
                    editedMemo?.let { old ->
                        viewModel.updateMemo(old, new) {
                            closeForm()
                            toast(R.string.toast_memo_saved)
                        }
                    }
                },
                modifier = modifier,
            )
        }
        val addSchedule: @Composable (Modifier) -> Unit = { modifier ->
            AddPane(
                draft = draft,
                onDraftChange = { draft = it },
                today = today,
                busy = viewModel.busy,
                message = viewModel.message,
                onSave = {
                    viewModel.add(draft) { saved ->
                        closeForm()
                        tab = saved.homeTab(today)
                        if (twoPane) selectedId = saved.id
                        val later = itemsAfterThisWeek(listOf(saved), today).isNotEmpty()
                        toast(if (later) R.string.toast_added_later else R.string.toast_added)
                    }
                },
                modifier = modifier,
            )
        }
        val memoDetail: @Composable (Memo, Modifier) -> Unit = { memo, modifier ->
            MemoDetailPane(
                memo = memo,
                load = viewModel::loadMemo,
                busy = viewModel.busy,
                message = viewModel.message,
                onEdit = {
                    startAdding(AddForm.EDIT_MEMO)
                    selectedMemoId = memo.id
                    editedMemo = memo
                    memoDraft = memo.fullText
                },
                onDelete = {
                    viewModel.deleteMemo(memo.id) {
                        selectedMemoId = null
                        toast(R.string.toast_memo_deleted)
                    }
                },
                modifier = modifier,
            )
        }
        val detail: @Composable (ScheduleItem, Modifier) -> Unit = { item, modifier ->
            DetailPane(
                item = item,
                today = today,
                onDoneChange = {
                    // 완료하면 목록에서 빠지므로, 보던 일정이 다른 일정으로 바뀌지 않게 고정한다.
                    selectedId = item.id
                    setDone(item, it)
                },
                onStatusChange = { status ->
                    if (status != item.status) {
                        selectedId = item.id
                        viewModel.setStatus(item.id, status)
                        toast(R.string.toast_status) { viewModel.setStatus(item.id, item.status) }
                    }
                },
                onPriorityChange = { priority ->
                    if (priority != item.priority) {
                        selectedId = item.id
                        viewModel.setPriority(item.id, priority)
                        toast(R.string.toast_priority) { viewModel.setPriority(item.id, item.priority) }
                    }
                },
                modifier = modifier,
            )
        }

        when {
            connecting -> ConnectScreen(viewModel, onClose = closeForm)
            twoPane -> Row(Modifier.fillMaxSize()) {
                list(Modifier.width(listWidth).fillMaxHeight())
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(top = 16.dp, end = 16.dp, bottom = 16.dp)
                        .background(palette.surface, RoundedCornerShape(28.dp))
                        .padding(start = 24.dp, top = 32.dp, end = 24.dp, bottom = 24.dp),
                ) {
                    when {
                        adding == AddForm.SCHEDULE -> addSchedule(Modifier.fillMaxSize())
                        adding == AddForm.MEMO -> addMemo(Modifier.fillMaxSize())
                        adding == AddForm.EDIT_MEMO -> editMemo(Modifier.fillMaxSize())
                        shown != null -> detail(shown, Modifier.fillMaxSize())
                        shownMemo != null -> memoDetail(shownMemo, Modifier.fillMaxSize())
                        else -> EmptyDetail()
                    }
                }
            }
            adding == AddForm.SCHEDULE -> SinglePage(onBack = closeForm) { addSchedule(it) }
            adding == AddForm.MEMO -> SinglePage(onBack = closeForm) { addMemo(it) }
            adding == AddForm.EDIT_MEMO -> SinglePage(onBack = closeForm) { editMemo(it) }
            shown != null -> SinglePage(onBack = closeDetail) { detail(shown, it) }
            shownMemo != null -> SinglePage(onBack = closeDetail) { memoDetail(shownMemo, it) }
            else -> list(Modifier.fillMaxSize())
        }

        SnackbarHost(
            hostState = toasts,
            snackbar = { Toast(it) },
            // 아래쪽 큰 단추를 가리지 않는 높이
            modifier = Modifier
                .align(Alignment.BottomStart)
                .width(listWidth)
                .padding(start = 20.dp, end = 16.dp, bottom = 82.dp),
        )
    }
}

/** 접은 화면에서 상세나 새 일정이 화면 전체를 쓸 때 */
@Composable
private fun SinglePage(onBack: () -> Unit, content: @Composable (Modifier) -> Unit) {
    Column(Modifier.fillMaxSize().padding(start = 20.dp, top = 4.dp, end = 20.dp, bottom = 16.dp)) {
        BackButton(onBack)
        content(Modifier.weight(1f).padding(top = 8.dp))
    }
}

@Composable
private fun Toast(data: SnackbarData) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.toast, RoundedCornerShape(16.dp))
            .heightIn(min = 52.dp)
            .padding(start = 18.dp, end = 6.dp),
    ) {
        Text(data.visuals.message, color = palette.onToast, fontSize = 15.sp, modifier = Modifier.weight(1f))
        data.visuals.actionLabel?.let { label ->
            TextButton(onClick = data::performAction) {
                Text(
                    text = label,
                    color = palette.onToast,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    textDecoration = TextDecoration.Underline,
                )
            }
        }
    }
}

private fun firstToShow(openItems: List<ScheduleItem>, tab: ScheduleTab, today: LocalDate): ScheduleItem? {
    val rows = itemsIn(tab, openItems, today)
    return rows.find { it.start == today }
        ?: rows.firstOrNull()
        ?: itemsAfterThisWeek(openItems, today).firstOrNull().takeIf { tab == ScheduleTab.THIS_WEEK }
}

private val SyncTimeFormat = DateTimeFormatter.ofPattern("M월 d일 HH:mm", Locale.KOREAN)

@Composable
private fun syncNotice(sync: SyncState, now: Long): Notice {
    sync.error?.let { return Notice(it, isError = true) }
    val syncedAt = sync.syncedAt ?: return Notice(stringResource(R.string.not_synced), isError = false)
    val minutes = ((now - syncedAt) / 60_000).toInt()
    val text = when {
        minutes < 1 -> stringResource(R.string.synced_now)
        minutes < 60 -> stringResource(R.string.synced_minutes, minutes)
        else -> stringResource(
            R.string.synced_at,
            SyncTimeFormat.format(Instant.ofEpochMilli(syncedAt).atZone(ZoneId.systemDefault())),
        )
    }
    return Notice(text, isError = false)
}
