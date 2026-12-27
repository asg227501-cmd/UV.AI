package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.data.AppRepository
import com.example.data.SecurePrefs
import com.example.data.UvDatabase
import com.example.services.ScheduledAlarmManager
import com.example.services.VoiceToolExecutor
import com.example.update.GitHubUpdateChecker
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(application: Application) {
    val database: UvDatabase = UvDatabase.getInstance(application)
    val repository: AppRepository = AppRepository(database)
    val prefs: SecurePrefs = SecurePrefs(application)
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // Required for persistent WebSockets
        .writeTimeout(15, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()
    val apiHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()
    val alarmManager: ScheduledAlarmManager = ScheduledAlarmManager(application, repository)
    val toolExecutor: VoiceToolExecutor = VoiceToolExecutor(
        context = application,
        repository = repository,
        prefs = prefs,
        httpClient = apiHttpClient,
        alarmManager = alarmManager
    )
    val updateChecker: GitHubUpdateChecker = GitHubUpdateChecker(
        context = application,
        httpClient = apiHttpClient,
        repository = repository
    )
}

class UvApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createNotificationChannels()
        container.repository.log("INFO", "App", "UV.ai initialized")
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val wakeChannel = NotificationChannel(
                CHANNEL_WAKE_WORD,
                getString(R.string.wake_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.wake_notification_channel_desc)
                setShowBadge(false)
            }

            val scheduledChannel = NotificationChannel(
                CHANNEL_SCHEDULED_WA,
                getString(R.string.scheduled_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.scheduled_channel_desc)
            }

            manager.createNotificationChannel(wakeChannel)
            manager.createNotificationChannel(scheduledChannel)
        }
    }

    companion object {
        const val CHANNEL_WAKE_WORD = "uv_wake_word_channel"
        const val CHANNEL_SCHEDULED_WA = "uv_scheduled_wa_channel"
    }
}
