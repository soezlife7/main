package io.github.soezlife7.schedulelist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.soezlife7.schedulelist.R
import io.github.soezlife7.schedulelist.schedule.Memo
import io.github.soezlife7.schedulelist.schedule.NewMemo

@Composable
fun MemoCard(memo: Memo, highlighted: Boolean, onClick: () -> Unit, onDoneChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(bottom = 6.dp)
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (highlighted) palette.track else palette.surface)
            .clickable(onClick = onClick),
    ) {
        CheckMark(memo.isDone, memo.title, onDoneChange)
        Column(Modifier.weight(1f).padding(top = 8.dp, end = 14.dp, bottom = 8.dp)) {
            Text(
                text = memo.title,
                color = if (memo.isDone) palette.muted else palette.ink,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium,
                textDecoration = if (memo.isDone) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = LocalTextStyle.current.copy(lineBreak = KeepWords),
            )
            Text(
                text = memo.created.format(DayFormat),
                color = palette.muted,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

@Composable
fun MemoDetailPane(
    memo: Memo,
    load: suspend (String) -> String?,
    busy: Boolean,
    message: String?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var error by remember(memo.id) { mutableStateOf<String?>(null) }
    var loaded by remember(memo.id) { mutableStateOf(false) }
    var confirming by rememberSaveable(memo.id) { mutableStateOf(false) }
    // 저장해 둔 본문을 먼저 보여주고, 열 때마다 노션에서 다시 받는다.
    LaunchedEffect(memo.id) {
        error = load(memo.id)
        loaded = error == null
    }

    Column(modifier) {
        SelectionContainer(Modifier.weight(1f)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                PageTitle(memo.title)
                FieldLabel(memo.created.format(DayFormat), Modifier.padding(top = 8.dp, bottom = 22.dp))
                val body = memo.body
                val placeholder = when {
                    body == null && error == null -> R.string.memo_loading
                    body?.isEmpty() == true -> R.string.memo_no_body
                    else -> null
                }
                Text(
                    text = placeholder?.let { stringResource(it) } ?: body.orEmpty(),
                    color = if (placeholder == null) palette.ink else palette.muted,
                    fontSize = 17.sp,
                    lineHeight = 27.sp,
                    style = LocalTextStyle.current.copy(lineBreak = KeepWords),
                )
            }
        }
        FormMessage(message ?: error)
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(
                text = stringResource(R.string.memo_delete),
                enabled = !busy,
                onClick = { confirming = true },
                modifier = Modifier.weight(1f),
            )
            // 최신 본문을 받은 다음에 고쳐야 노션에서 바꾼 내용을 덮어쓰지 않는다.
            PrimaryButton(
                text = stringResource(R.string.memo_edit),
                enabled = loaded && !busy,
                onClick = onEdit,
                modifier = Modifier.weight(1f),
            )
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.memo_delete_title)) },
            text = { Text(stringResource(R.string.memo_delete_help)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        onDelete()
                    },
                ) { Text(stringResource(R.string.memo_delete), color = palette.late) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

/** 새 메모와 메모 수정이 같은 칸을 쓴다. */
@Composable
fun MemoFormPane(
    title: String,
    text: String,
    onTextChange: (String) -> Unit,
    busy: Boolean,
    message: String?,
    onSave: (NewMemo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val new = NewMemo.from(text)

    Column(modifier) {
        PageTitle(title)
        FieldLabel(stringResource(R.string.add_memo_help), Modifier.padding(top = 8.dp, bottom = 14.dp))
        InputField(
            label = stringResource(R.string.section_memo),
            value = text,
            onValueChange = onTextChange,
            placeholder = stringResource(R.string.add_memo_example),
            singleLine = false,
            modifier = Modifier.weight(1f).focusRequester(focus),
        )
        FormMessage(message)
        PrimaryButton(
            text = stringResource(if (busy) R.string.add_saving else R.string.add_save),
            onClick = { new?.let(onSave) },
            enabled = new != null && !busy,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}
