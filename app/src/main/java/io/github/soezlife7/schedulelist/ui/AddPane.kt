package io.github.soezlife7.schedulelist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.soezlife7.schedulelist.R
import io.github.soezlife7.schedulelist.schedule.NewSchedule
import io.github.soezlife7.schedulelist.schedule.Priorities
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

fun emptyDraft(today: LocalDate) = NewSchedule(title = "", start = today, priority = Priorities[1])

@Composable
fun AddPane(
    draft: NewSchedule,
    onDraftChange: (NewSchedule) -> Unit,
    today: LocalDate,
    busy: Boolean,
    message: String?,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val setStart = { start: LocalDate? ->
        // 종료일은 시작일보다 빠를 수 없다.
        onDraftChange(draft.copy(start = start, end = draft.end?.takeIf { start != null && it >= start }))
    }
    Column(modifier) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            PageTitle(stringResource(R.string.add))

            FieldLabel(stringResource(R.string.add_title), Modifier.padding(top = 22.dp, bottom = 8.dp))
            InputField(
                label = stringResource(R.string.add_title),
                value = draft.title,
                onValueChange = { onDraftChange(draft.copy(title = it)) },
                placeholder = stringResource(R.string.add_title_example),
            )

            FieldLabel(stringResource(R.string.add_date), Modifier.padding(top = 22.dp, bottom = 8.dp))
            Choices(
                options = listOf(
                    today to stringResource(R.string.add_today),
                    today.plusDays(1) to stringResource(R.string.add_tomorrow),
                    null to stringResource(R.string.no_date),
                ),
                selected = draft.start,
                onSelect = setStart,
            )
            DateField(
                text = draft.start?.format(DayFormat) ?: stringResource(R.string.add_pick_date),
                value = draft.start,
                onPick = setStart,
            )
            draft.start?.let { start ->
                FieldLabel(stringResource(R.string.add_end), Modifier.padding(top = 22.dp))
                DateField(
                    text = draft.end?.format(DayFormat) ?: stringResource(R.string.add_one_day),
                    value = draft.end,
                    notBefore = start,
                    onPick = { onDraftChange(draft.copy(end = it)) },
                    onClear = { onDraftChange(draft.copy(end = null)) },
                )
            }

            FieldLabel(stringResource(R.string.label_priority), Modifier.padding(top = 22.dp, bottom = 8.dp))
            Choices(Priorities.map { it to it }, draft.priority.orEmpty(), { onDraftChange(draft.copy(priority = it)) })

            Text(
                text = stringResource(R.string.add_help),
                color = palette.muted,
                fontSize = 15.sp,
                lineHeight = 23.sp,
                modifier = Modifier.padding(vertical = 22.dp),
            )
        }
        FormMessage(message)
        PrimaryButton(
            text = stringResource(if (busy) R.string.add_saving else R.string.add_save),
            onClick = onSave,
            enabled = draft.isValid && !busy,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(
    text: String,
    value: LocalDate?,
    onPick: (LocalDate) -> Unit,
    notBefore: LocalDate? = null,
    onClear: (() -> Unit)? = null,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.outline, shape)
            .clickable(role = Role.Button) { picking = true }
            .padding(start = 16.dp),
    ) {
        Text(
            text = text,
            color = if (value == null) palette.muted else palette.ink,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
        )
        if (value != null && onClear != null) {
            TextButton(onClick = onClear) { Text(stringResource(R.string.add_clear)) }
        }
    }
    if (picking) {
        // DatePicker는 날짜를 UTC 자정으로 주고받는다.
        val initial = value ?: notBefore ?: LocalDate.now()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initial.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        val picked = state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (picked != null) onPick(picked)
                        picking = false
                    },
                    enabled = picked != null && (notBefore == null || picked >= notBefore),
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) }
            },
        ) { DatePicker(state) }
    }
}
