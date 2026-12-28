package io.github.soezlife7.schedulelist.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.soezlife7.schedulelist.R
import io.github.soezlife7.schedulelist.schedule.NewSchedule
import io.github.soezlife7.schedulelist.schedule.Priorities
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun AddScreen(viewModel: ScheduleViewModel, onClose: () -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var start by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var end by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var priority by rememberSaveable { mutableStateOf<String?>(null) }
    val new = NewSchedule(title, start, end, priority)
    DisposableEffect(Unit) { onDispose { viewModel.clearForm() } }

    FormPage(title = stringResource(R.string.add), onClose = onClose) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(stringResource(R.string.add_title)) },
            modifier = Modifier.fillMaxWidth(),
        )
        DateField(stringResource(R.string.add_start), start) { picked ->
            start = picked
            val last = end
            if (picked == null || (last != null && last < picked)) end = null
        }
        if (start != null) {
            DateField(stringResource(R.string.add_end), end, notBefore = start) { end = it }
        }
        Text(stringResource(R.string.label_priority), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Priorities.forEach { option ->
                FilterChip(
                    selected = priority == option,
                    onClick = { priority = if (priority == option) null else option },
                    label = { Text(option) },
                )
            }
        }
        FormMessage(viewModel.message)
        Button(
            onClick = { viewModel.add(new, onSaved = onClose) },
            enabled = new.isValid && !viewModel.busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(if (viewModel.busy) R.string.add_saving else R.string.add_save))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(
    label: String,
    value: LocalDate?,
    notBefore: LocalDate? = null,
    onChange: (LocalDate?) -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { picking = true }) {
            Text("$label: ${value?.format(DateFormat) ?: stringResource(R.string.add_no_date)}")
        }
        if (value != null) {
            TextButton(onClick = { onChange(null) }) { Text(stringResource(R.string.add_clear)) }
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
                        onChange(picked)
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
