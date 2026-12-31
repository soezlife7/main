package io.github.soezlife7.schedulelist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.soezlife7.schedulelist.R
import io.github.soezlife7.schedulelist.schedule.Memo
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleTab
import io.github.soezlife7.schedulelist.schedule.daysLate
import io.github.soezlife7.schedulelist.schedule.itemsAfterThisWeek
import io.github.soezlife7.schedulelist.schedule.itemsIn
import java.time.DayOfWeek
import java.time.LocalDate

/** 제목 아래 한 줄. 마지막으로 맞춘 시각이나 오류를 보여준다. */
data class Notice(val text: String, val isError: Boolean)

@Composable
fun ListPane(
    openItems: List<ScheduleItem>,
    memos: List<Memo>,
    /** 노션의 메모를 연결에 공유하지 않았으면 false */
    memosShared: Boolean,
    today: LocalDate,
    notice: Notice,
    tab: ScheduleTab,
    onTabChange: (ScheduleTab) -> Unit,
    /** 펼친 화면에서 오른쪽에 보이는 일정이나 메모 */
    highlightedId: String?,
    onSelect: (ScheduleItem) -> Unit,
    onSelectMemo: (Memo) -> Unit,
    onMemoDoneChange: (Memo, Boolean) -> Unit,
    onDoneChange: (ScheduleItem, Boolean) -> Unit,
    onRefresh: (() -> Unit)?,
    onConnect: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(start = 20.dp, end = 16.dp)) {
        Header(today, notice, onRefresh, onConnect)
        Tabs(openItems, memos, today, tab, onTabChange)

        val rows = itemsIn(tab, openItems, today)
        val later = if (tab == ScheduleTab.THIS_WEEK) itemsAfterThisWeek(openItems, today) else emptyList()
        LazyColumn(Modifier.weight(1f).padding(top = 16.dp)) {
            val row: @Composable (ScheduleItem) -> Unit = { item ->
                ItemCard(
                    item = item,
                    today = today,
                    highlighted = item.id == highlightedId,
                    onClick = { onSelect(item) },
                    onDoneChange = { onDoneChange(item, it) },
                )
            }
            val empty = when {
                tab != ScheduleTab.MEMO -> R.string.list_empty.takeIf { rows.isEmpty() }
                !memosShared -> R.string.memo_not_shared
                else -> R.string.memo_empty.takeIf { memos.isEmpty() }
            }
            if (empty != null) {
                item(key = "empty") {
                    Text(
                        text = stringResource(empty),
                        color = palette.muted,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 40.dp),
                    )
                }
            }
            if (tab == ScheduleTab.MEMO) {
                val card: @Composable (Memo) -> Unit = { memo ->
                    MemoCard(
                        memo = memo,
                        highlighted = memo.id == highlightedId,
                        onClick = { onSelectMemo(memo) },
                        onDoneChange = { onMemoDoneChange(memo, it) },
                    )
                }
                val (done, open) = memos.partition { it.isDone }
                items(open, key = { it.id }) { card(it) }
                if (done.isNotEmpty()) {
                    item(key = "done") { SectionHeading(stringResource(R.string.section_done, done.size)) }
                    items(done, key = { it.id }) { card(it) }
                }
            }
            days(rows, today, row)
            if (later.isNotEmpty()) {
                item(key = "later") { SectionHeading(stringResource(R.string.section_later)) }
                // 다른 달의 날짜가 섞이므로 날짜 칸에 달도 적는다.
                days(later, today, row, showMonth = true)
            }
        }
        PrimaryButton(
            text = stringResource(if (tab == ScheduleTab.MEMO) R.string.add_memo else R.string.add),
            icon = R.drawable.ic_add,
            onClick = onAdd,
            enabled = tab != ScheduleTab.MEMO || memosShared,
            modifier = Modifier.padding(top = 12.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun Header(today: LocalDate, notice: Notice, onRefresh: (() -> Unit)?, onConnect: () -> Unit) {
    Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = today.format(DayFormat),
            color = palette.ink,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            letterSpacing = (-0.5).sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (onRefresh != null) {
            IconButton(onClick = onRefresh) {
                Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.refresh), tint = palette.muted)
            }
        }
        IconButton(onClick = onConnect) {
            Icon(painterResource(R.drawable.ic_link), stringResource(R.string.connect), tint = palette.muted)
        }
    }
    Text(
        text = notice.text,
        color = if (notice.isError) palette.late else palette.muted,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun Tabs(
    items: List<ScheduleItem>,
    memos: List<Memo>,
    today: LocalDate,
    selected: ScheduleTab,
    onSelect: (ScheduleTab) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .padding(top = 18.dp)
            .fillMaxWidth()
            .background(palette.track, RoundedCornerShape(16.dp))
            .padding(4.dp)
            .selectableGroup(),
    ) {
        TabTitles.forEach { (tab, title) ->
            val on = tab == selected
            val name = stringResource(title)
            val count = if (tab == ScheduleTab.MEMO) memos.count { !it.isDone } else itemsIn(tab, items, today).size
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    // 네 탭이 좁은 화면에도 들어가도록 이름이 긴 탭을 넓게 잡는다.
                    .weight(name.length + 2f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) palette.ink else palette.track)
                    .selectable(selected = on, role = Role.Tab) { onSelect(tab) },
            ) {
                Text(
                    text = "$name $count",
                    color = if (on) palette.onInk else palette.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        color = palette.muted,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp, bottom = 10.dp).semantics { heading() },
    )
}

/** 같은 날 시작하는 일정을 날짜 하나로 묶는다. */
private fun LazyListScope.days(
    items: List<ScheduleItem>,
    today: LocalDate,
    row: @Composable (ScheduleItem) -> Unit,
    showMonth: Boolean = false,
) {
    items(items.groupBy { it.start }.toList(), key = { (day, _) -> day?.toString() ?: "no-date" }) { (day, dayItems) ->
        Row(Modifier.padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (day != null) DayBadge(day, isToday = day == today, showMonth = showMonth)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                dayItems.forEach { row(it) }
            }
        }
    }
}

@Composable
private fun DayBadge(day: LocalDate, isToday: Boolean, showMonth: Boolean) {
    val color = when {
        isToday -> palette.onInk
        day.dayOfWeek == DayOfWeek.SUNDAY -> palette.late
        day.dayOfWeek == DayOfWeek.SATURDAY -> palette.saturday
        else -> palette.ink
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(44.dp)
            .heightIn(min = 56.dp)
            .background(if (isToday) palette.ink else palette.background, RoundedCornerShape(14.dp))
            .padding(vertical = 6.dp),
    ) {
        if (showMonth) Text("${day.monthValue}월", color = palette.muted, fontSize = 13.sp, lineHeight = 16.sp)
        Text("${day.dayOfMonth}", color = color, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold)
        Text(day.format(WeekdayFormat), color = color, fontSize = 13.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun ItemCard(
    item: ScheduleItem,
    today: LocalDate,
    highlighted: Boolean,
    onClick: () -> Unit,
    onDoneChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (highlighted) palette.track else palette.surface)
            .clickable(onClick = onClick),
    ) {
        CheckMark(item.isDone, item.title, onDoneChange)
        Column(Modifier.weight(1f).padding(top = 8.dp, end = 14.dp, bottom = 8.dp)) {
            Text(
                text = item.title,
                color = if (item.isDone) palette.muted else palette.ink,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium,
                textDecoration = if (item.isDone) TextDecoration.LineThrough else null,
                style = LocalTextStyle.current.copy(lineBreak = KeepWords),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 3.dp),
            ) {
                val daysLate = item.daysLate(today)
                if (daysLate > 0) LateBadge(daysLate)
                if (item.priority == HighPriority) HighBadge()
                Text(
                    text = item.metaText(LocalResources.current, today),
                    color = palette.muted,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
