package io.github.soezlife7.schedulelist.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.soezlife7.schedulelist.R
import io.github.soezlife7.schedulelist.schedule.Priorities

/** 한국어 제목이 낱말 가운데에서 끊기지 않게 한다. */
val KeepWords = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase)

val HighPriority = Priorities.first()

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(27.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.ink,
            contentColor = palette.onInk,
            disabledContainerColor = palette.muted,
            disabledContentColor = palette.onInk,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 54.dp),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = 54.dp)) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PageTitle(text: String) {
    Text(
        text = text,
        color = palette.ink,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        style = LocalTextStyle.current.copy(lineBreak = KeepWords),
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, color = palette.muted, fontSize = 14.sp, lineHeight = 20.sp, modifier = modifier)
}

@Composable
fun BackButton(onClick: () -> Unit) {
    // 화살표가 본문 왼쪽 끝에 맞도록 단추의 빈자리만큼 당긴다.
    IconButton(onClick = onClick, modifier = Modifier.offset(x = (-14).dp).size(48.dp)) {
        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back), tint = palette.ink)
    }
}

/** 나란히 놓인 단추에서 하나를 고른다. */
@Composable
fun <T> Choices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Row(modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (value, name) ->
            val on = value == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(shape)
                    .background(if (on) palette.ink else palette.surface)
                    .border(1.dp, if (on) palette.ink else palette.outline, shape)
                    .selectable(selected = on, role = Role.RadioButton) { onSelect(value) },
            ) {
                Text(
                    text = name,
                    color = if (on) palette.onInk else palette.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun CheckMark(done: Boolean, title: String, onDoneChange: (Boolean) -> Unit) {
    val description = stringResource(if (done) R.string.widget_undo_done else R.string.widget_mark_done, title)
    val shape = RoundedCornerShape(7.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(18.dp))
            .toggleable(value = done, role = Role.Checkbox, onValueChange = onDoneChange)
            .semantics { contentDescription = description },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(22.dp)
                .background(if (done) palette.ink else palette.surface, shape)
                .border(2.dp, palette.ink, shape),
        ) {
            if (done) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = palette.onInk)
        }
    }
}

@Composable
fun LateBadge(days: Int) {
    Text(
        text = stringResource(R.string.widget_late, days),
        color = palette.onLate,
        fontSize = 13.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier.background(palette.late, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp),
    )
}

@Composable
fun HighBadge() {
    Text(
        text = HighPriority,
        color = palette.ink,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        modifier = Modifier
            .border(1.dp, palette.ink, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

@Composable
fun InputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    /** false면 여러 줄을 적고, 주어진 높이를 채운다. */
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val shape = RoundedCornerShape(14.dp)
    val style = LocalTextStyle.current.copy(color = palette.ink, fontSize = 18.sp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        textStyle = style,
        cursorBrush = SolidColor(palette.ink),
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        decorationBox = { field ->
            Box(
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .background(palette.surface, shape)
                    .border(2.dp, palette.ink, shape)
                    .then(if (singleLine) Modifier else Modifier.fillMaxHeight())
                    .padding(horizontal = 16.dp, vertical = if (singleLine) 0.dp else 14.dp),
            ) {
                if (value.isEmpty()) Text(placeholder, style = style, color = palette.muted)
                field()
            }
        },
    )
}

@Composable
fun FormMessage(text: String?) {
    if (text != null) Text(text, color = palette.late, fontSize = 15.sp, lineHeight = 23.sp)
}
