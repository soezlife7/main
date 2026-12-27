package io.github.soezlife7.schedulelist

import android.app.Application
import android.content.Context
import io.github.soezlife7.schedulelist.notion.NotionScheduleRepository
import io.github.soezlife7.schedulelist.notion.SyncStateFile
import io.github.soezlife7.schedulelist.notion.UrlConnectionTransport
import io.github.soezlife7.schedulelist.settings.ConnectionStore
import io.github.soezlife7.schedulelist.settings.EncryptedConnectionStore
import io.github.soezlife7.schedulelist.widget.SyncWorker
import io.github.soezlife7.schedulelist.widget.updateScheduleWidgets
import java.io.File

/** 앱 화면, 위젯, 예약 작업이 같은 저장소를 쓴다. */
class ScheduleListApp : Application() {
    val connections: ConnectionStore by lazy { EncryptedConnectionStore(this) }

    val notion: NotionScheduleRepository by lazy {
        NotionScheduleRepository(
            connections = connections,
            file = SyncStateFile(File(filesDir, "schedule.json")),
            transport = UrlConnectionTransport(),
            onLocalChange = {
                updateScheduleWidgets(this)
                SyncWorker.syncNow(this)
            },
        )
    }
}

val Context.scheduleApp: ScheduleListApp get() = applicationContext as ScheduleListApp
