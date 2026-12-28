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
import io.github.soezlife7.schedulelist.schedule.Priorities
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleStatus
import io.github.soezlife7.schedulelist.schedule.ScheduleTab
import io.github.soezlife7.schedulelist.schedule.daysLate
import io.github.soezlife7.schedulelist.schedule.itemsIn
import io.github.soezlife7.schedulelist.scheduleApp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class WidgetContent(
    val connected: Boolean,
    val items: List<ScheduleItem> = emptyList(),
    val error: String? = null,
)

private fun Context.widgetContent(): Flow<WidgetContent> =
    combine(scheduleApp.connections.connection, scheduleApp.notion.state) { connection, state ->
        WidgetContent(connection != null, state.visibleItems, state.error)
    }

class ScheduleWidget(
    private val content: (Context) -> Flow<WidgetContent> = { it.widgetContent() },
) : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val flow = content(context)
        provideContent {
            val current by flow.collectAsState(initial = null)
            val tab = currentState(SelectedTab)?.let(ScheduleTab::valueOf) ?: ScheduleTab.THIS_WEEK
            current?.let { Widget(it, tab, LocalDate.now()) }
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

class SetDoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ItemId] ?: return
        context.scheduleApp.notion.setDone(id, parameters[Done] ?: return)
    }
}

class SelectTabAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val tab = parameters[TabName] ?: return
        updateAppWidgetState(context, glanceId) { it[SelectedTab] = tab }
        ScheduleWidget().update(context, glanceId)
    }
}

/** 고른 시안의 색. 어두운 화면 색은 시안에 없어 밝은 색을 뒤집어 정했다. */
private object WidgetColors {
    val background = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF1C1D21))
    val ink = ColorProvider(day = Color(0xFF17181C), night = Color(0xFFF1F1EE))
    val onInk = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF17181C))
    val muted = ColorProvider(day = Color(0xFF5C5D63), night = Color(0xFFB4B5BB))
    val track = ColorProvider(day = Color(0xFFF4F4F1), night = Color(0xFF2B2C31))
    val divider = ColorProvider(day = Color(0xFFE2E2DD), night = Color(0xFF3A3B41))
    val late = ColorProvider(day = Color(0xFFC3251A), night = Color(0xFFFFB4A9))
    val onLate = ColorProvider(day = Color(0xFFFFFFFF), night = Color(0xFF690005))
    val saturday = ColorProvider(day = Color(0xFF1D4FC4), night = Color(0xFFAFC6FF))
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
        Header(today, canAdd = content.connected)
        if (!content.connected) {
            Message(context.getString(R.string.widget_connect))
            return@Column
        }
        Spacer(GlanceModifier.height(10.dp))
        Tabs(content.items, tab, today)
        content.error?.let {
            Text(
                text = it,
                maxLines = 2,
                style = TextStyle(color = WidgetColors.late, fontSize = 12.sp),
                modifier = GlanceModifier.padding(start = 4.dp, top = 6.dp),
            )
        }
        val rows = itemsIn(tab, content.items, today)
        if (rows.isEmpty()) {
            Message(context.getString(R.string.widget_empty))
        } else {
            LazyColumn(GlanceModifier.fillMaxWidth().defaultWeight().padding(top = 4.dp)) {
                items(rows) { ItemRow(it, today) }
            }
        }
    }
}

@Composable
private fun Header(today: LocalDate, canAdd: Boolean) {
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
                contentDescription = context.getString(R.string.add),
                onClick = actionStartActivity<MainActivity>(actionParametersOf(OpenAdd to true)),
                backgroundColor = WidgetColors.ink,
                contentColor = WidgetColors.onInk,
            )
        }
    }
}

private val TabTitles = listOf(
    ScheduleTab.THIS_WEEK to R.string.section_this_week,
    ScheduleTab.OVERDUE to R.string.section_overdue,
    ScheduleTab.NO_DATE to R.string.section_no_date,
)

@Composable
private fun Tabs(items: List<ScheduleItem>, selected: ScheduleTab, today: LocalDate) {
    val context = LocalContext.current
    Row(GlanceModifier.fillMaxWidth().background(WidgetColors.track).cornerRadius(16.dp).padding(4.dp)) {
        TabTitles.forEach { (tab, title) ->
            val on = tab == selected
            val left = itemsIn(tab, items, today).count { !it.isDone }
            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .height(44.dp)
                    .cornerRadius(12.dp)
                    .background(if (on) WidgetColors.ink else WidgetColors.track)
                    .clickable(actionRunCallback<SelectTabAction>(actionParametersOf(TabName to tab.name))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${context.getString(title)} $left",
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
private fun ItemRow(item: ScheduleItem, today: LocalDate) {
    val context = LocalContext.current
    Column(GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DayColumn(item.start)
            CheckBox(
                checked = item.isDone,
                onCheckedChange = actionRunCallback<SetDoneAction>(
                    actionParametersOf(ItemId to item.id, Done to !item.isDone),
                ),
                colors = CheckboxDefaults.colors(
                    checkedColor = WidgetColors.ink,
                    uncheckedColor = WidgetColors.ink,
                ),
                modifier = GlanceModifier.semantics {
                    contentDescription = context.getString(
                        if (item.isDone) R.string.widget_undo_done else R.string.widget_mark_done,
                        item.title,
                    )
                },
            )
            Column(
                GlanceModifier
                    .defaultWeight()
                    .padding(start = 6.dp)
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                Text(
                    text = item.title,
                    maxLines = 2,
                    style = TextStyle(
                        color = if (item.isDone) WidgetColors.muted else WidgetColors.ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                )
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
        if (day != null) Text(day.format(Weekday), style = TextStyle(color = color, fontSize = 13.sp))
    }
}

@Composable
private fun Details(item: ScheduleItem, today: LocalDate) {
    val context = LocalContext.current
    val daysLate = if (item.isDone) 0 else item.daysLate(today)
    val until = item.end?.takeIf { it != item.start && daysLate == 0 }
    val meta = listOfNotNull(
        until?.let { context.getString(R.string.widget_until, it.format(DayFormat)) },
        item.status.label.takeIf { item.status != ScheduleStatus.TODO },
        item.step,
        item.project,
    ).joinToString(" · ").ifEmpty { item.status.label }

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

private val HighPriority = Priorities.first()
private val DayFormat = DateTimeFormatter.ofPattern("M월 d일 E", Locale.KOREAN)
private val Weekday = DateTimeFormatter.ofPattern("E", Locale.KOREAN)
