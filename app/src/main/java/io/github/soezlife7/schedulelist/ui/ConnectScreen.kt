package io.github.soezlife7.schedulelist.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.soezlife7.schedulelist.R

@Composable
fun ConnectScreen(viewModel: ScheduleViewModel, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val sync by viewModel.syncState.collectAsStateWithLifecycle()

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 16.dp)
            .widthIn(max = 560.dp),
    ) {
        BackButton(onClose)
        PageTitle(stringResource(R.string.connect))
        val current = connection
        if (current != null) {
            Body(stringResource(R.string.connect_current, current.sourceTitle), FontWeight.SemiBold)
            Body(stringResource(R.string.disconnect_help))
            if (sync.unsentIds.isNotEmpty()) {
                FormMessage(stringResource(R.string.disconnect_pending, sync.unsentIds.size))
            }
            SecondaryButton(stringResource(R.string.disconnect), !viewModel.busy, viewModel::disconnect)
        } else {
            Body(stringResource(R.string.connect_help))
            InputField(
                label = stringResource(R.string.connect_token),
                value = viewModel.tokenInput,
                onValueChange = { viewModel.tokenInput = it },
                placeholder = stringResource(R.string.connect_token),
                visualTransformation = PasswordVisualTransformation(),
                // 비밀번호 키보드는 입력한 내용을 학습하거나 추천하지 않는다.
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
            )
            FormMessage(viewModel.message)
            if (viewModel.sources.isEmpty()) {
                PrimaryButton(
                    text = stringResource(if (viewModel.busy) R.string.connect_finding else R.string.connect_find),
                    onClick = { viewModel.findSources(onConnected = onClose) },
                    enabled = viewModel.tokenInput.isNotBlank() && !viewModel.busy,
                )
            } else {
                Body(stringResource(R.string.connect_choose))
                viewModel.sources.forEach { source ->
                    SecondaryButton(source.title, !viewModel.busy) { viewModel.choose(source, onConnected = onClose) }
                }
            }
        }
    }
}

@Composable
private fun Body(text: String, weight: FontWeight = FontWeight.Normal) {
    Text(text, color = palette.ink, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = weight)
}

@Composable
private fun SecondaryButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}
