package io.github.soezlife7.schedulelist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.soezlife7.schedulelist.R
import io.github.soezlife7.schedulelist.schedule.Memo
import io.github.soezlife7.schedulelist.schedule.NewMemo

@Composable
fun MemoCard(memo: Memo, highlighted: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .padding(bottom = 6.dp)
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (highlighted) palette.track else palette.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(
            text = memo.title,
            color = palette.ink,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.Medium,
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

@Composable
fun MemoDetailPane(memo: Memo, load: suspend (String) -> String?, modifier: Modifier = Modifier) {
    var error by remember(memo.id) { mutableStateOf<String?>(null) }
    // 저장해 둔 본문을 먼저 보여주고, 열 때마다 노션에서 다시 받는다.
    LaunchedEffect(memo.id) { error = load(memo.id) }
    val links = LocalUriHandler.current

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
        FormMessage(error)
        memo.url?.let { url ->
            PrimaryButton(
                text = stringResource(R.string.memo_open),
                onClick = { links.openUri(url) },
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
fun AddMemoPane(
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
        PageTitle(stringResource(R.string.add_memo))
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
