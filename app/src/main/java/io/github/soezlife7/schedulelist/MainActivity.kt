package io.github.soezlife7.schedulelist

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.soezlife7.schedulelist.ui.ScheduleApp
import io.github.soezlife7.schedulelist.ui.ScheduleListTheme

class MainActivity : ComponentActivity() {
    private var addRequested by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 접거나 펼쳐서 다시 만들어질 때는 위젯의 추가 요청을 되풀이하지 않는다.
        if (savedInstanceState == null) readRequest(intent)
        enableEdgeToEdge()
        setContent {
            ScheduleListTheme {
                ScheduleApp(addRequested = addRequested, onAddRequestHandled = { addRequested = false })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readRequest(intent)
    }

    private fun readRequest(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_ADD, false)) addRequested = true
    }

    companion object {
        const val EXTRA_ADD = "add"
    }
}
