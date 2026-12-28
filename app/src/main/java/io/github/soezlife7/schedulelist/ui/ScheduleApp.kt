package io.github.soezlife7.schedulelist.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.soezlife7.schedulelist.R
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleSection
import io.github.soezlife7.schedulelist.schedule.groupBySection
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 이 너비부터 목록과 상세를 나란히 보여준다. 폴드7의 접은 화면은 이보다 좁고 펼친 화면은 넓다. */
private val TwoPaneMinWidth = 600.dp

private enum class Page { LIST, ADD, CONNECT }

@Composable
fun ScheduleApp(
    addRequested: Boolean = false,
    onAddRequestHandled: () -> Unit = {},
    viewModel: ScheduleViewModel = viewModel(),
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val sync by viewModel.syncState.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(Page.LIST) }

    LaunchedEffect(addRequested) {
        if (addRequested) {
            page = Page.ADD
            onAddRequestHandled()
        }
    }
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    BackHandler(enabled = page != Page.LIST) { page = Page.LIST }

    when (page) {
        Page.LIST -> ScheduleScreen(
            items = items,
            today = LocalDate.now(),
            notice = when {
                connection == null -> stringResource(R.string.sample_notice)
                else -> sync.error ?: sync.syncedAt?.let {
                    stringResource(R.string.synced_at, TimeFormat.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())))
                } ?: stringResource(R.string.not_synced)
            },
            noticeIsError = connection != null && sync.error != null,
            onDoneChange = viewModel::setDone,
            onRefresh = if (connection == null) null else viewModel::refresh,
            onAdd = { page = Page.ADD },
            onConnect = { page = Page.CONNECT },
        )
        Page.ADD -> AddScreen(viewModel, onClose = { page = Page.LIST })
        Page.CONNECT -> ConnectScreen(viewModel, onClose = { page = Page.LIST })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    items: List<ScheduleItem>,
    today: LocalDate,
    notice: String,
    noticeIsError: Boolean,
    onDoneChange: (String, Boolean) -> Unit,
    onRefresh: (() -> Unit)?,
    onAdd: () -> Unit,
    onConnect: () -> Unit,
) {
    // 접거나 펼쳐도 고른 일정이 유지된다.
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = items.find { it.id == selectedId }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val twoPane = maxWidth >= TwoPaneMinWidth
        val detailOnly = !twoPane && selected != null
        BackHandler(enabled = detailOnly) { selectedId = null }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    navigationIcon = {
                        if (detailOnly) {
                            IconButton(onClick = { selectedId = null }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_back),
                                    contentDescription = stringResource(R.string.back),
                                )
                            }
                        }
                    },
                    actions = {
                        if (onRefresh != null) {
                            IconButton(onClick = onRefresh) {
                                Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.refresh))
                            }
                        }
                        IconButton(onClick = onConnect) {
                            Icon(painterResource(R.drawable.ic_link), stringResource(R.string.connect))
                        }
                    },
                )
            },
            floatingActionButton = {
                if (!detailOnly) {
                    FloatingActionButton(onClick = onAdd) {
                        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add))
                    }
                }
            },
        ) { padding ->
            val content = Modifier.fillMaxSize().padding(padding)
            when {
                twoPane -> Row(content) {
                    ScheduleList(items, today, notice, noticeIsError, selectedId, { selectedId = it }, onDoneChange, Modifier.weight(1f))
                    VerticalDivider()
                    if (selected == null) {
                        EmptyDetail(Modifier.weight(1f))
                    } else {
                        ScheduleDetail(selected, Modifier.weight(1f))
                    }
                }
                selected != null -> ScheduleDetail(selected, content)
                else -> ScheduleList(items, today, notice, noticeIsError, selectedId, { selectedId = it }, onDoneChange, content)
            }
        }
    }
}

@Composable
private fun ScheduleList(
    items: List<ScheduleItem>,
    today: LocalDate,
    notice: String,
    noticeIsError: Boolean,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onDoneChange: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 마지막 일정이 추가 버튼에 가리지 않도록 아래를 비운다.
    LazyColumn(modifier, contentPadding = PaddingValues(bottom = 88.dp)) {
        item(key = "notice") {
            Text(
                text = notice,
                style = MaterialTheme.typography.bodySmall,
                color = if (noticeIsError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        groupBySection(items, today).forEach { (section, sectionItems) ->
            item(key = section.name) {
                Text(
                    text = "${stringResource(section.title)} ${sectionItems.size}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (section == ScheduleSection.OVERDUE) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
                        .semantics { heading() },
                )
            }
            items(sectionItems, key = { "item-${it.id}" }) { item ->
                ScheduleRow(
                    item = item,
                    selected = item.id == selectedId,
                    onClick = { onSelect(item.id) },
                    onDoneChange = { onDoneChange(item.id, it) },
                )
            }
        }
    }
}

@Composable
private fun ScheduleRow(
    item: ScheduleItem,
    selected: Boolean,
    onClick: () -> Unit,
    onDoneChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = {
            Text(
                text = item.title,
                textDecoration = if (item.isDone) TextDecoration.LineThrough else null,
            )
        },
        supportingContent = { Text("${item.dateText()} · ${item.status.label}") },
        leadingContent = { Checkbox(checked = item.isDone, onCheckedChange = onDoneChange) },
        colors = ListItemDefaults.colors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun ScheduleDetail(item: ScheduleItem, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(item.title, style = MaterialTheme.typography.headlineSmall)
        DetailField(R.string.label_status, item.status.label)
        DetailField(R.string.label_date, item.dateText())
        item.project?.let { DetailField(R.string.label_project, it) }
        item.step?.let { DetailField(R.string.label_step, it) }
        item.priority?.let { DetailField(R.string.label_priority, it) }
        if (item.memo.isNotBlank()) DetailField(R.string.label_memo, item.memo)
    }
}

@Composable
private fun DetailField(@StringRes label: Int, value: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun EmptyDetail(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.select_item),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private val TimeFormat = DateTimeFormatter.ofPattern("M월 d일 HH:mm", Locale.KOREAN)

internal val DateFormat = DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)

@Composable
private fun ScheduleItem.dateText(): String {
    val first = start ?: return stringResource(R.string.no_date)
    val last = end
    return if (last == null || last == first) {
        first.format(DateFormat)
    } else {
        "${first.format(DateFormat)} ~ ${last.format(DateFormat)}"
    }
}

@get:StringRes
private val ScheduleSection.title: Int
    get() = when (this) {
        ScheduleSection.OVERDUE -> R.string.section_overdue
        ScheduleSection.THIS_WEEK -> R.string.section_this_week
        ScheduleSection.LATER -> R.string.section_later
        ScheduleSection.NO_DATE -> R.string.section_no_date
        ScheduleSection.DONE -> R.string.section_done
    }
