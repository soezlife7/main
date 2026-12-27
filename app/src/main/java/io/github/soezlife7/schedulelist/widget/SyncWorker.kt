package io.github.soezlife7.schedulelist.widget

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.soezlife7.schedulelist.notion.SyncResult
import io.github.soezlife7.schedulelist.scheduleApp
import java.util.concurrent.TimeUnit

/** 앱이 닫혀 있어도 밀린 체크를 보내고 최신 일정을 받는다. 인터넷이 연결될 때까지 기다린다. */
class SyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val result = applicationContext.scheduleApp.notion.sync()
        updateScheduleWidgets(applicationContext)
        return if (result == SyncResult.RETRY_LATER && runAttemptCount < MAX_ATTEMPTS) {
            Result.retry()
        } else {
            // 실패한 이유는 화면에 보여준다. 정기 새로고침은 계속한다.
            Result.success()
        }
    }

    companion object {
        private const val MAX_ATTEMPTS = 5
        private const val REFRESH_MINUTES = 30L
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        /** 이미 기다리는 작업이 있으면 바꾼다. 보낼 내용은 파일에 있어 사라지지 않는다. */
        fun syncNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                "sync-now",
                ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<SyncWorker>()
                    .setConstraints(online)
                    .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    .build(),
            )
        }

        fun syncPeriodically(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "sync-periodic",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SyncWorker>(REFRESH_MINUTES, TimeUnit.MINUTES)
                    .setConstraints(online)
                    .build(),
            )
        }
    }
}
