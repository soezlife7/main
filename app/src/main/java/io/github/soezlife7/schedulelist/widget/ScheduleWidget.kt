package io.github.soezlife7.schedulelist.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.CheckboxDefaults
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import io.github.soezlife7.schedulelist.MainActivity
import io.github.soezlife7.schedulelist.R
import io.github.soezlife7.schedulelist.schedule.Memo
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleTab
import io.github.soezlife7.schedulelist.schedule.daysLate
import io.github.soezlife7.schedulelist.schedule.itemsIn
import io.github.soezlife7.schedulelist.scheduleApp
import io.github.soezlife7.schedulelist.ui.DarkPalette
import io.github.soezlife7.schedulelist.ui.DayFormat
import io.github.soezlife7.schedulelist.ui.HighPriority
import io.github.soezlife7.schedulelist.ui.LightPalette
import io.github.soezlife7.schedulelist.ui.Palette
import io.github.soezlife7.schedulelist.ui.TabTitles
import io.github.soezlife7.schedulelist.ui.WeekdayFormat
import io.github.soezlife7.schedulelist.ui.metaText
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

data class WidgetContent(
    val connected: Boolean,
    val items: List<ScheduleItem> = emptyList(),
    val memos: List<Memo> = emptyList(),
    /** 노션의 메모를 연결에 공유하지 않았으면 false */
    val memosShared: Boolean = true,
    val error: String? = null,
)

private fun Context.widgetContent(): Flow<WidgetContent> =
    combine(scheduleApp.connections.connection, scheduleApp.notion.state) { connection, state ->
        WidgetContent(connection != null, state.visibleItems, state.visibleMemos, state.memoSourceId != null, state.error)
    }

class ScheduleWidget(
    private val content: (Context) -> Flow<WidgetContent> = { it.widgetContent() },
) : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val flow = content(context)
        // 처음 그릴 때부터 내용이 있어야 빈 위젯이 잠깐 보이지 않는다.
        val initial = flow.first()
        provideContent {
            val current by flow.collectAsState(initial)
            val tab = currentState(SelectedTab)?.let(ScheduleTab::valueOf) ?: ScheduleTab.THIS_WEEK
            Widget(current, tab, LocalDate.now())
        }
    }
}

class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScheduleWidget()

    /** 첫 위젯을 놓았을 때 */
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        SyncWorker.syncPeriodically(context)
        SyncWorker.syncNow(context)
    }
}

suspend fun updateScheduleWidgets(context: Context) = ScheduleWidget().updateAll(context)

val SelectedTab = stringPreferencesKey("tab")

private val TabName = ActionParameters.Key<String>("tab")
private val ItemId = ActionParameters.Key<String>("item-id")
private val Done = ActionParameters.Key<Boolean>("done")
private val OpenAdd = ActionParameters.Key<Boolean>(MainActivity.EXTRA_ADD)
private val OpenAddMemo = ActionParameters.Key<Boolean>(MainActivity.EXTRA_ADD_MEMO)
private val OpenMemo = ActionParameters.Key<String>(MainActivity.EXTRA_MEMO_ID)

class SetDoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ItemId] ?: return
        context.scheduleApp.notion.setDone(id, parameters[Done] ?: return)
    }
}

class SetMemoDoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ItemId] ?: return
        context.scheduleApp.notion.setMemoDone(id, parameters[Done] ?: return)
    }
}

class SelectTabAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val tab = parameters[TabName] ?: return
        updateAppWidgetState(context, glanceId) { it[SelectedTab] = tab }
        ScheduleWidget().update(context, glanceId)
    }
}

/** 앱과 같은 색을 쓴다. 시안에서 위젯은 흰 바탕이고 탭 바탕은 앱보다 밝다. */
private object WidgetColors {
    private fun color(pick: (Palette) -> Color) = ColorProvider(day = pick(LightPalette), night = pick(DarkPalette))

    val background = color { it.surface }
    val ink = color { it.ink }
    val onInk = color { it.onInk }
    val muted = color { it.muted }
    val track = color { it.widgetTrack }
    val divider = color { it.divider }
    val late = color { it.late }
    val onLate = color { it.onLate }
    val saturday = color { it.saturday }
}

@Composable
private fun Widget(content: WidgetContent, tab: ScheduleTab, today: LocalDate) {
    val context = LocalContext.current
    Column(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(android.R.dimen.system_app_widget_background_radius)
            .background(WidgetColors.background)
            .padding(start = 16.dp, top = 16.dp, end = 16.dp),
    ) {
        val inMemos = tab == ScheduleTab.MEMO
        Header(today, inMemos, canAdd = content.connected && (!inMemos || content.memosShared))
        if (!content.connected) {
            Message(context.getString(R.string.widget_connect))
            return@Column
        }
        Spacer(GlanceModifier.height(10.dp))
        Tabs(content, tab, today)
        content.error?.let {
            Text(
                text = it,
                maxLines = 2,
                style = TextStyle(color = WidgetColors.late, fontSize = 12.sp),
                modifier = GlanceModifier.padding(start = 4.dp, top = 6.dp),
            )
        }
        val rows = itemsIn(tab, content.items, today)
        if (inMemos) {
            when {
                !content.memosShared -> Message(context.getString(R.string.memo_not_shared))
                content.memos.isEmpty() -> Message(context.getString(R.string.memo_empty))
                else -> LazyColumn(GlanceModifier.fillMaxWidth().defaultWeight().padding(top = 4.dp)) {
                    val (done, open) = content.memos.partition { it.isDone }
                    items(open) { MemoRow(it) }
                    if (done.isNotEmpty()) {
                        item { SectionHeading(context.getString(R.string.section_done, done.size)) }
                        items(done) { MemoRow(it) }
                    }
                }
            }
        } else if (rows.isEmpty()) {
            Message(context.getString(R.string.widget_empty))
        } else {
            LazyColumn(GlanceModifier.fillMaxWidth().defaultWeight().padding(top = 4.dp)) {
                items(rows) { ItemRow(it, today) }
            }
        }
    }
}

@Composable
private fun Header(today: LocalDate, inMemos: Boolean, canAdd: Boolean) {
    val context = LocalContext.current
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = today.format(DayFormat),
            maxLines = 1,
            style = TextStyle(color = WidgetColors.ink, fontSize = 24.sp, fontWeight = FontWeight.Bold),
            modifier = GlanceModifier
                .defaultWeight()
                .padding(start = 4.dp)
                .clickable(actionStartActivity<MainActivity>()),
        )
        if (canAdd) {
            CircleIconButton(
                imageProvider = ImageProvider(R.drawable.ic_add),
                contentDescription = context.getString(if (inMemos) R.string.add_memo else R.string.add),
                onClick = actionStartActivity<MainActivity>(
                    actionParametersOf((if (inMemos) OpenAddMemo else OpenAdd) to true),
                ),
                backgroundColor = WidgetColors.ink,
                contentColor = WidgetColors.onInk,
            )
        }
    }
}

@Composable
private fun Tabs(content: WidgetContent, selected: ScheduleTab, today: LocalDate) {
    val context = LocalContext.current
    Row(GlanceModifier.fillMaxWidth().background(WidgetColors.track).cornerRadius(16.dp).padding(4.dp)) {
        TabTitles.forEach { (tab, title) ->
            val on = tab == selected
            val name = context.getString(title)
            val left = if (tab == ScheduleTab.MEMO) {
                content.memos.count { !it.isDone }
            } else {
                itemsIn(tab, content.items, today).count { !it.isDone }
            }
            // 가장 긴 탭은 글자 길이만큼 쓰고, 나머지 탭이 남은 너비를 똑같이 나눈다.
            val width = if (tab == ScheduleTab.NO_DATE) {
                GlanceModifier.padding(horizontal = 8.dp)
            } else {
                GlanceModifier.defaultWeight()
            }
            Box(
                modifier = width
                    .height(44.dp)
                    .cornerRadius(12.dp)
                    .background(if (on) WidgetColors.ink else WidgetColors.track)
                    .clickable(actionRunCallback<SelectTabAction>(actionParametersOf(TabName to tab.name))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "$name $left",
                    maxLines = 1,
                    style = TextStyle(
                        color = if (on) WidgetColors.onInk else WidgetColors.ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

@Composable
private fun Message(text: String) {
    Box(
        modifier = GlanceModifier.fillMaxSize().padding(16.dp).clickable(actionStartActivity<MainActivity>()),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = TextStyle(color = WidgetColors.muted, fontSize = 14.sp))
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = TextStyle(color = WidgetColors.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium),
        modifier = GlanceModifier.padding(start = 4.dp, top = 14.dp, bottom = 4.dp),
    )
}

@Composable
private fun DoneCheckBox(title: String, done: Boolean, onChange: Action) {
    val context = LocalContext.current
    CheckBox(
        checked = done,
        onCheckedChange = onChange,
        colors = CheckboxDefaults.colors(
            checkedColor = WidgetColors.ink,
            uncheckedColor = WidgetColors.ink,
        ),
        modifier = GlanceModifier.semantics {
            contentDescription = context.getString(
                if (done) R.string.widget_undo_done else R.string.widget_mark_done,
                title,
            )
        },
    )
}

@Composable
private fun RowTitle(title: String, done: Boolean) {
    Text(
        text = title,
        maxLines = 2,
        style = TextStyle(
            color = if (done) WidgetColors.muted else WidgetColors.ink,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
        ),
    )
}

@Composable
private fun MemoRow(memo: Memo) {
    Column(GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DoneCheckBox(
                title = memo.title,
                done = memo.isDone,
                onChange = actionRunCallback<SetMemoDoneAction>(
                    actionParametersOf(ItemId to memo.id, Done to !memo.isDone),
                ),
            )
            Column(
                GlanceModifier
                    .defaultWeight()
                    .padding(start = 6.dp)
                    .clickable(actionStartActivity<MainActivity>(actionParametersOf(OpenMemo to memo.id))),
            ) {
                RowTitle(memo.title, memo.isDone)
                Text(
                    text = memo.created.format(DayFormat),
                    maxLines = 1,
                    style = TextStyle(color = WidgetColors.muted, fontSize = 13.sp),
                    modifier = GlanceModifier.padding(top = 3.dp),
                )
            }
        }
        Box(GlanceModifier.fillMaxWidth().height(1.dp).background(WidgetColors.divider)) {}
    }
}

@Composable
private fun ItemRow(item: ScheduleItem, today: LocalDate) {
    Column(GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DayColumn(item.start)
            DoneCheckBox(
                title = item.title,
                done = item.isDone,
                onChange = actionRunCallback<SetDoneAction>(
                    actionParametersOf(ItemId to item.id, Done to !item.isDone),
                ),
            )
            Column(
                GlanceModifier
                    .defaultWeight()
                    .padding(start = 6.dp)
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                RowTitle(item.title, item.isDone)
                Details(item, today)
            }
        }
        Box(GlanceModifier.fillMaxWidth().height(1.dp).background(WidgetColors.divider)) {}
    }
}

@Composable
private fun DayColumn(day: LocalDate?) {
    val color = when (day?.dayOfWeek) {
        null -> WidgetColors.muted
        DayOfWeek.SUNDAY -> WidgetColors.late
        DayOfWeek.SATURDAY -> WidgetColors.saturday
        else -> WidgetColors.ink
    }
    Column(GlanceModifier.width(34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = day?.dayOfMonth?.toString() ?: "–",
            style = TextStyle(color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold),
        )
        if (day != null) Text(day.format(WeekdayFormat), style = TextStyle(color = color, fontSize = 13.sp))
    }
}

@Composable
private fun Details(item: ScheduleItem, today: LocalDate) {
    val context = LocalContext.current
    val daysLate = if (item.isDone) 0 else item.daysLate(today)
    val meta = item.metaText(context.resources, today)

    Row(GlanceModifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        if (daysLate > 0) {
            Text(
                text = context.getString(R.string.widget_late, daysLate),
                style = TextStyle(color = WidgetColors.onLate, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                modifier = GlanceModifier
                    .background(WidgetColors.late)
                    .cornerRadius(6.dp)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
            Spacer(GlanceModifier.width(6.dp))
        }
        if (item.priority == HighPriority && !item.isDone) {
            // Glance에는 테두리가 없어 진한 상자 안에 배경색 상자를 넣는다.
            Box(GlanceModifier.background(WidgetColors.ink).cornerRadius(6.dp).padding(1.dp)) {
                Text(
                    text = HighPriority,
                    style = TextStyle(color = WidgetColors.ink, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    modifier = GlanceModifier
                        .background(WidgetColors.background)
                        .cornerRadius(5.dp)
                        .padding(horizontal = 5.dp),
                )
            }
            Spacer(GlanceModifier.width(6.dp))
        }
        Text(meta, maxLines = 1, style = TextStyle(color = WidgetColors.muted, fontSize = 13.sp))
    }
}
