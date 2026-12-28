package io.github.soezlife7.schedulelist.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.soezlife7.schedulelist.R
import io.github.soezlife7.schedulelist.schedule.Priorities
import io.github.soezlife7.schedulelist.schedule.ScheduleItem
import io.github.soezlife7.schedulelist.schedule.ScheduleStatus
import io.github.soezlife7.schedulelist.schedule.daysLate
import java.time.LocalDate

@Composable
fun DetailPane(
    item: ScheduleItem,
    today: LocalDate,
    onDoneChange: (Boolean) -> Unit,
    onStatusChange: (ScheduleStatus) -> Unit,
    onPriorityChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            PageTitle(item.title)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                val daysLate = if (item.isDone) 0 else item.daysLate(today)
                if (daysLate > 0) LateBadge(daysLate)
                if (item.priority == HighPriority && !item.isDone) HighBadge()
                Text(item.dateText(LocalResources.current), color = palette.ink, fontSize = 16.sp, lineHeight = 24.sp)
            }
            FieldLabel(stringResource(R.string.label_status), Modifier.padding(top = 22.dp, bottom = 8.dp))
            Choices(ScheduleStatus.entries.map { it to it.label }, item.status, onStatusChange)
            FieldLabel(stringResource(R.string.label_priority), Modifier.padding(top = 18.dp, bottom = 8.dp))
            Choices(Priorities.map { it to it }, item.priority.orEmpty(), onPriorityChange)

            Column(Modifier.padding(top = 22.dp, bottom = 12.dp)) {
                Field(stringResource(R.string.label_project), item.project)
                Field(stringResource(R.string.label_step), item.step)
                Field(stringResource(R.string.label_assignee), item.assignee)
                Field(stringResource(R.string.label_memo), item.memo)
                HorizontalDivider(color = palette.divider)
            }
        }
        PrimaryButton(
            text = stringResource(if (item.isDone) R.string.undo_done else R.string.mark_done),
            onClick = { onDoneChange(!item.isDone) },
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun Field(label: String, value: String?) {
    HorizontalDivider(color = palette.divider)
    Row(Modifier.padding(vertical = 13.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(label, color = palette.muted, fontSize = 16.sp, lineHeight = 24.sp, modifier = Modifier.width(64.dp))
        Text(
            text = value.orEmpty().ifBlank { stringResource(R.string.empty_value) },
            color = palette.ink,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            style = LocalTextStyle.current.copy(lineBreak = KeepWords),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun EmptyDetail(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.select_item), color = palette.muted, fontSize = 16.sp, textAlign = TextAlign.Center)
    }
}
