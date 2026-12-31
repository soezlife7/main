package io.github.soezlife7.schedulelist

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.soezlife7.schedulelist.ui.OpenRequest
import io.github.soezlife7.schedulelist.ui.ScheduleApp
import io.github.soezlife7.schedulelist.ui.ScheduleListTheme

class MainActivity : ComponentActivity() {
    private var request by mutableStateOf<OpenRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 접거나 펼쳐서 다시 만들어질 때는 위젯의 요청을 되풀이하지 않는다.
        if (savedInstanceState == null) readRequest(intent)
        enableEdgeToEdge()
        setContent {
            ScheduleListTheme {
                ScheduleApp(request = request, onRequestHandled = { request = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readRequest(intent)
    }

    private fun readRequest(intent: Intent) {
        val memoId = intent.getStringExtra(EXTRA_MEMO_ID)
        request = when {
            intent.getBooleanExtra(EXTRA_ADD, false) -> OpenRequest.AddSchedule
            intent.getBooleanExtra(EXTRA_ADD_MEMO, false) -> OpenRequest.AddMemo
            memoId != null -> OpenRequest.ShowMemo(memoId)
            else -> return
        }
    }

    companion object {
        const val EXTRA_ADD = "add"
        const val EXTRA_ADD_MEMO = "add_memo"
        const val EXTRA_MEMO_ID = "memo_id"
    }
}
