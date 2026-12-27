package io.github.soezlife7.schedulelist.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.soezlife7.schedulelist.R

@Composable
fun ConnectScreen(viewModel: ScheduleViewModel, onClose: () -> Unit) {
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val sync by viewModel.syncState.collectAsStateWithLifecycle()
    val close = {
        viewModel.clearForm()
        onClose()
    }

    FormPage(title = stringResource(R.string.connect), onClose = close) {
        connection?.let { current ->
            Text(
                stringResource(R.string.connect_current, current.sourceTitle),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(stringResource(R.string.disconnect_help))
            if (sync.pending.isNotEmpty()) {
                FormMessage(stringResource(R.string.disconnect_pending, sync.pending.size))
            }
            OutlinedButton(onClick = viewModel::disconnect, enabled = !viewModel.busy) {
                Text(stringResource(R.string.disconnect))
            }
            return@FormPage
        }

        Text(stringResource(R.string.connect_help))
        OutlinedTextField(
            value = viewModel.tokenInput,
            onValueChange = { viewModel.tokenInput = it },
            label = { Text(stringResource(R.string.connect_token)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            // 비밀번호 키보드는 입력한 내용을 학습하거나 추천하지 않는다.
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        FormMessage(viewModel.message)
        if (viewModel.sources.isEmpty()) {
            Button(
                onClick = { viewModel.findSources(onConnected = close) },
                enabled = viewModel.tokenInput.isNotBlank() && !viewModel.busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (viewModel.busy) R.string.connect_finding else R.string.connect_find))
            }
        } else {
            Text(stringResource(R.string.connect_choose))
            viewModel.sources.forEach { source ->
                OutlinedButton(
                    onClick = { viewModel.choose(source, onConnected = close) },
                    enabled = !viewModel.busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(source.title) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormPage(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@Composable
fun FormMessage(text: String?) {
    if (text != null) Text(text, color = MaterialTheme.colorScheme.error)
}
