package io.github.soezlife7.schedulelist.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.components.Scaffold
import androidx.glance.appwidget.components.TitleBar
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import io.github.soezlife7.schedulelist.MainActivity
import io.github.soezlife7.schedulelist.R
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleSection
import io.github.soezlife7.schedulelist.schedule.groupBySection
import io.github.soezlife7.schedulelist.scheduleApp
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

/** 위젯에 보일 묶음. 완료한 일정은 노션 보기처럼 바로 사라지고, 이번 주 이후 일정은 앱에서 본다. */
private val WidgetSections = listOf(
    ScheduleSection.OVERDUE to R.string.section_overdue,
    ScheduleSection.THIS_WEEK to R.string.section_this_week,
    ScheduleSection.NO_DATE to R.string.section_no_date,
)

class ScheduleWidget(
    private val content: (Context) -> Flow<WidgetContent> = { it.widgetContent() },
) : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val flow = content(context)
        provideContent {
            val current by flow.collectAsState(initial = null)
            GlanceTheme { current?.let { Widget(it, LocalDate.now()) } }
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

private val ItemId = ActionParameters.Key<String>("item-id")
private val OpenAdd = ActionParameters.Key<Boolean>(MainActivity.EXTRA_ADD)

class CompleteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        context.scheduleApp.notion.setDone(parameters[ItemId] ?: return, true)
    }
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        SyncWorker.syncNow(context)
    }
}

@Composable
private fun Widget(content: WidgetContent, today: LocalDate) {
    val context = LocalContext.current
    Scaffold(
        titleBar = {
            TitleBar(
                startIcon = ImageProvider(R.drawable.ic_list),
                title = context.getString(R.string.app_name),
                iconColor = GlanceTheme.colors.primary,
                textColor = GlanceTheme.colors.onSurface,
                actions = {
                    if (content.connected) {
                        CircleIconButton(
                            imageProvider = ImageProvider(R.drawable.ic_refresh),
                            contentDescription = context.getString(R.string.refresh),
                            onClick = actionRunCallback<RefreshAction>(),
                            backgroundColor = null,
                            contentColor = GlanceTheme.colors.onSurface,
                        )
                        CircleIconButton(
                            imageProvider = ImageProvider(R.drawable.ic_add),
                            contentDescription = context.getString(R.string.add),
                            onClick = actionStartActivity<MainActivity>(actionParametersOf(OpenAdd to true)),
                            backgroundColor = null,
                            contentColor = GlanceTheme.colors.onSurface,
                        )
                    }
                },
            )
        },
        horizontalPadding = 8.dp,
    ) {
        val groups = groupBySection(content.items, today).toMap()
        val sections = WidgetSections.mapNotNull { (section, title) -> groups[section]?.let { title to it } }
        when {
            !content.connected -> Message(context.getString(R.string.widget_connect))
            sections.isEmpty() -> Message(content.error ?: context.getString(R.string.widget_empty))
            else -> LazyColumn(GlanceModifier.fillMaxSize()) {
                content.error?.let { error ->
                    item {
                        Text(
                            text = error,
                            style = TextStyle(color = GlanceTheme.colors.error, fontSize = 12.sp),
                            modifier = GlanceModifier.padding(8.dp),
                        )
                    }
                }
                sections.forEach { (title, items) ->
                    item { SectionTitle("${context.getString(title)} ${items.size}", title == R.string.section_overdue) }
                    items(items) { ItemRow(it) }
                }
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
        Text(text, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp))
    }
}

@Composable
private fun SectionTitle(text: String, overdue: Boolean) {
    Text(
        text = text,
        style = TextStyle(
            color = if (overdue) GlanceTheme.colors.error else GlanceTheme.colors.primary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        ),
        modifier = GlanceModifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun ItemRow(item: ScheduleItem) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckBox(
            checked = false,
            onCheckedChange = actionRunCallback<CompleteAction>(actionParametersOf(ItemId to item.id)),
            modifier = GlanceModifier.semantics { contentDescription = "${item.title} 완료" },
        )
        Column(
            modifier = GlanceModifier
                .defaultWeight()
                .padding(vertical = 6.dp, horizontal = 4.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            Text(
                text = item.title,
                maxLines = 1,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp),
            )
            item.shortDate()?.let {
                Text(
                    text = it,
                    maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp),
                )
            }
        }
    }
}

private val ShortDate = DateTimeFormatter.ofPattern("M/d(E)", Locale.KOREAN)

private fun ScheduleItem.shortDate(): String? {
    val first = start ?: return null
    val last = end
    return if (last == null || last == first) {
        first.format(ShortDate)
    } else {
        "${first.format(ShortDate)} ~ ${last.format(ShortDate)}"
    }
}
