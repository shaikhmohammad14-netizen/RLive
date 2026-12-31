package app.rlive.mumbai

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.rlive.mumbai.core.di.AppContainer
import app.rlive.mumbai.data.work.DataSyncWorker
import org.maplibre.android.MapLibre
import java.util.concurrent.TimeUnit

class RLiveApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MapLibre.getInstance(this)
        createNotificationChannels()
        schedulePeriodicFeedCheck()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val serviceChannel = NotificationChannel(
                CHANNEL_SERVICE_ALERTS,
                "Service & Timetable Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Updates about bundled timetable freshness and verified service advisories."
            }
            nm.createNotificationChannel(serviceChannel)
        }
    }

    private fun schedulePeriodicFeedCheck() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<DataSyncWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "rlive_feed_metadata_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        const val CHANNEL_SERVICE_ALERTS = "rlive_service_alerts"
    }
}
