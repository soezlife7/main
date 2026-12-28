package io.github.soezlife7.schedulelist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.soezlife7.schedulelist.ui.ScheduleApp
import io.github.soezlife7.schedulelist.ui.ScheduleListTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ScheduleListTheme {
                ScheduleApp()
            }
        }
    }
}
