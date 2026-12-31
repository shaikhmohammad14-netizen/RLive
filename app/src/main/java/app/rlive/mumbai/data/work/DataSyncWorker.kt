package app.rlive.mumbai.data.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.rlive.mumbai.RLiveApp

class DataSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? RLiveApp ?: return Result.failure()
        return try {
            app.container.repository.refreshFeedStatus()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
